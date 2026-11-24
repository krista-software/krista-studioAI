# Krista Studio AI Extension

## Overview

The **Krista Studio AI Extension** leverages generative AI to streamline and enhance the development of conversational workflows within Krista Studio. This extension automates the creation of conversation steps, generates content for agents and conversations, and provides intelligent assistance for building robust business process automations.

**Krista** is built on the principle that conversations are the most effective way to develop applications and products. The Studio AI extension makes it easier to model and automate business processes by transforming plain language descriptions into fully structured conversation components.

## Key Features

✅ **Step Generation** - Transform plain language descriptions into fully structured conversation steps
✅ **Content Generation** - Automatically generate titles, descriptions, and icons for agents and conversations
✅ **Test Data Generation** - Create realistic test data for variables and fields
✅ **Status Message Generation** - Generate contextual status messages for conversation steps
✅ **Image Generation** - Create custom icons and images using AI
✅ **Problem Solving** - Generate meaningful outputs based on problem statements and input variables
✅ **Asynchronous Processing** - Support for long-running AI operations with job tracking

## Quick Start Guide

1. **Add Extension**: Select the Studio AI extension from the Krista catalog and add it to your workspace
2. **Configure LLM**: Set up Primary LLM (Claude or OpenAI) with your API key
3. **Test Connection**: Verify configuration in the Diagnostics tab
4. **Start Using**: Begin generating conversation steps and content using AI

## Documentation Structure

### Getting Started
- [Extension Configuration](pages/ExtensionConfiguration.md) - Complete setup and configuration guide
- [Extension Location and Details](pages/ExtensionLocationAndDetails.md) - Extension metadata and location
- [Release Notes](pages/releaseNotes.md) - Version history and updates

### Step Generation
- [Generate Step JSON](pages/GenerateStepJSON.md) - Create conversation steps from text descriptions
- [Generate Step JSON Job](pages/GenerateStepJSONJob.md) - Asynchronous step generation with job tracking
- [Get Job Result](pages/GetJobResult.md) - Retrieve results from asynchronous jobs
- [Submit Answer to LLM Question](pages/SubmitAnswerToLLMQuestion.md) - Respond to AI questions during step generation
- [Generate Step Info](pages/GenerateStepInfo.md) - Generate titles and descriptions for conversation steps

### Steps
- [Manage Info Step](pages/steps/ManageInfoStep.md) - Create, update, and delete variables using natural language

### Content Generation
- [Generate Content for Agent](pages/GenerateContentForAgent.md) - Generate agent titles, descriptions, and icons
- [Generate Content for Conversation](pages/GenerateContentForConversation.md) - Generate conversation titles, descriptions, and icons
- [Generate Image](pages/GenerateImage.md) - Create custom images using AI

### Data Generation
- [Generate Test Data](pages/GenerateTestData.md) - Create test data for text variables
- [Generate Test Samples For Fields](pages/GenerateTestSamplesForFields.md) - Generate realistic test samples for multiple fields
- [Generate Status Messages](pages/GenerateStatusMessages.md) - Create contextual status messages

### Problem Solving
- [Solve A Problem](pages/SolveAProblem.md) - Generate outputs based on problem statements and inputs

## Support & Resources

- **Extension Version**: 2.5.8
- **Domain**: AI for Studio
- **Ecosystem**: AI (Krista)
- **Java Version**: Java 21
- **LLM Support**: Claude, OpenAI (Primary LLM required, Fallback LLM optional)

## Need Help?

Refer to the [Extension Configuration](pages/ExtensionConfiguration.md) guide for detailed setup instructions, or explore individual catalog request pages for specific use cases and examples.