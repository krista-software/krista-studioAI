# Extension Configuration

## Overview

The Studio AI Extension requires configuration of LLM (Large Language Model) API keys to function properly. This guide
walks you through the complete setup process, from adding the extension to your workspace to testing the connection.

## Configuration Parameters

The Studio AI Extension has the following configuration parameters:

| Parameter                | Type           | Required | Description                                                                   | Example              |
|--------------------------|----------------|----------|-------------------------------------------------------------------------------|----------------------|
| **Use Test Data**        | Checkbox       | No       | When enabled, LLM attributes below will be ignored and test data will be used | Unchecked (default)  |
| **Primary LLM**          | Radio Button   | Yes      | The primary language model to use for AI operations                           | Claude, OpenAI       |
| **Primary LLM API Key**  | Text (Secured) | Yes      | API key for the primary LLM provider                                          | API key              |
| **Fallback LLM**         | Radio Button   | No       | Optional fallback language model if primary fails                             | Claude, OpenAI       |
| **Fallback LLM API Key** | Text (Secured) | No       | API key for the fallback LLM provider                                         | API key

## Step-by-Step Setup

### 1. Add Extension to Workspace

1. Navigate to the Krista catalog
2. Locate the **Studio AI Extension** in the **AI** ecosystem under the **AI for Studio** domain
3. Click **Add to Workspace**

### 2. Access Setup Page

1. Once added, navigate to the extension's **Setup** tab
2. The Setup UI panel displays two main sections:
    - **Attributes**: LLM configuration options
    - **Security**: Access point selection

![Setup Page](../_media/ExtensionConfiguration_SetupPage.png)

### 3. Configure Attributes

Under the **Attributes** section:

- **Use Test Data**:
    - Check this box if you want to use test data instead of actual LLM responses
    - Useful for testing and development without consuming LLM API credits
    - Leave unchecked for production use

### 4. Configure Primary LLM (Required)

Under the **Attributes** section, configure the Primary LLM:

#### Primary LLM

1. **Primary LLM**: Select your preferred LLM provider using the radio buttons
    - **Claude**: Anthropic's Claude model - excellent for reasoning and code generation
    - **OpenAI**: OpenAI's GPT models - versatile for various AI tasks

2. **Primary LLM API Key**: Enter your API key for the selected provider
    - For **Claude**: Enter your Anthropic API key
    - For **OpenAI**: Enter your OpenAI API key

### 5. Configure Fallback LLM (Optional)

Optionally, configure a Fallback LLM for redundancy:

#### Fallback LLM

1. **Fallback LLM**: Select a secondary LLM provider using the radio buttons
    - Choose a different provider than your Primary LLM for better redundancy
    - Leave unselected if you don't need fallback support

2. **Fallback LLM API Key**: Enter your API key for the fallback provider
    - Required only if Fallback LLM is selected

> **Tip**: Configure a fallback LLM to ensure continuity if your primary LLM experiences downtime or rate limiting.

### 6. Validate Attributes

Before saving, you can validate your configuration:

1. Click the **Validate Attributes** button
2. The extension will test your API keys by making actual API calls
3. If validation fails, you will see an error message indicating the issue

### 7. Configure Security

Under the **Security** section:

- Select an access point from the dropdown list if any are available for serving this extension
- Access points control how the extension is accessed within your Krista environment

### 8. Save Configuration

1. Click **Save Changes** to apply the configuration
2. The extension will save your settings after successful validation

### 9. Test Connection

1. Navigate to the **Diagnostics** tab
2. Click **Test Connection**
3. The extension will verify:
    - Primary LLM API key is valid and accessible
    - Fallback LLM API key is valid (if configured)

**Expected Results**:

- ✅ **Success**: "LLM configuration test passed successfully" message indicates all LLMs are properly configured
- ❌ **Failure**: Error messages will indicate which LLM configuration is invalid

## Configuration Validation

The Studio AI Extension performs the following validations:

### Primary LLM Validation

- Checks if Primary LLM is selected
- Validates that Primary LLM API Key is provided
- Makes a test API call to verify the API key is valid

**Error Messages**:

- "Primary LLM is not configured. Please configure Primary LLM and Primary LLM API Key in the extension setup page" -
  Primary LLM or API key not configured
- "Primary LLM API test failed: [error details]" - API key is invalid or API call failed

### Fallback LLM Validation (if configured)

- Validates that Fallback LLM API Key is provided when Fallback LLM is selected
- Makes a test API call to verify the API key is valid

**Error Messages**:

- "Fallback LLM API test failed: [error details]" - Fallback API key is invalid or API call failed

## Security Considerations

### API Key Protection

- API keys are stored securely using Krista's secured field mechanism
- API keys are never displayed in the UI after saving
- API keys are encrypted at rest

### Access Control

- Use access points to control who can use the Studio AI Extension
- Limit access to authorized users only
- Monitor usage to prevent unauthorized access

### Data Privacy

- All prompts and generated content are processed by the configured LLMs
- Ensure your LLM providers comply with your organization's data privacy policies
- Avoid sending sensitive or confidential information through the extension

## Troubleshooting

### Issue: "Primary LLM is not configured" Error

**Cause**: Primary LLM or Primary LLM API Key is not configured

**Resolution**:

1. Navigate to the extension's Setup tab
2. Select a Primary LLM from the dropdown (Claude or OpenAI)
3. Enter a valid API key for the selected provider
4. Save changes and test connection again

### Issue: "Primary LLM API test failed" Error

**Cause**: The Primary LLM API key is invalid or the API is unreachable

**Resolution**:

1. Verify your API key is correct and has not expired
2. Check that your API key has sufficient permissions/credits
3. Ensure there are no network issues blocking API access
4. For Claude: Verify the key at [Anthropic Console](https://console.anthropic.com/)
5. For OpenAI: Verify the key at [OpenAI Platform](https://platform.openai.com/)
6. Save changes and test connection again

### Issue: "Fallback LLM API test failed" Error

**Cause**: The Fallback LLM API key is invalid or the API is unreachable

**Resolution**:

1. Verify your fallback API key is correct
2. Check that your API key has sufficient permissions/credits
3. If fallback is not needed, remove the Fallback LLM selection
4. Save changes and test connection again

### Issue: "Unsupported LLM" Error

**Cause**: An unsupported LLM type was somehow configured

**Resolution**:

1. Select either "Claude" or "OpenAI" from the dropdown
2. These are the only supported LLM providers
3. Save changes and test connection again

## Best Practices

### 1. Choose Appropriate LLMs

- **Claude**: Excellent for complex reasoning, code generation, and detailed analysis
- **OpenAI**: Versatile for various AI tasks with broad capabilities
- Consider cost, latency, and quality trade-offs for your use case

### 2. Configure Fallback for Reliability

- Set up a fallback LLM using a different provider than your primary
- This ensures continuity during provider outages or rate limiting
- Example: Primary = Claude, Fallback = OpenAI (or vice versa)

### 3. Test Before Production

- Always test the connection after configuration changes
- Verify generated outputs meet your quality standards
- Test with sample data before using in production workflows

### 4. Monitor Usage

- Track LLM API usage and costs through provider dashboards
- Set up alerts for unusual usage patterns
- Review generated content quality regularly

## Next Steps

After configuring the Studio AI Extension:

1. Explore the [catalog requests](../README.md#documentation-structure) to understand available features
2. Start with simple requests like [Generate Step Title](pages/GenerateStepTitle.md)
3. Progress to more complex operations like [Generate Step JSON](pages/GenerateStepJSON.md)
4. Review [best practices](../README.md#best-practices) for optimal usage

## See Also

- [Extension Location and Details](pages/ExtensionLocationAndDetails.md) - Extension metadata and information
- [Generate Step JSON](pages/GenerateStepJSON.md) - Create conversation steps using AI
- [Generate Image](pages/GenerateImage.md) - Generate custom images
- [Release Notes](pages/releaseNotes.md) - Version history and updates

