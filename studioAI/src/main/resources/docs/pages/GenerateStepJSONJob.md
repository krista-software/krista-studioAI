# Generate Step JSON Job

## Overview

The **Generate Step JSON Job** catalog request creates an asynchronous job to generate conversation step JSON from plain language descriptions. Unlike the synchronous [Generate Step JSON](pages/GenerateStepJSON.md) request, this request returns immediately with a Job ID, allowing you to check the status and retrieve results later using the [Get Job Result](pages/GetJobResult.md) request.

This is ideal for complex step generation that may take longer to complete, preventing timeouts and allowing for better user experience in the Studio interface.

## Request Details

| Property | Value |
|----------|-------|
| **Catalog Request Name** | Generate Step JSON Job |
| **Area** | Studio Generative AI |
| **Type** | CHANGE_SYSTEM |
| **Retry Support** | Yes |

## Input Parameters

| Parameter | Type | Required | Description | Example |
|-----------|------|----------|-------------|---------|
| **Query** | Text | Yes | Plain language description of what the step should do | "Create a step that validates user input and calls an API" |
| **Conversation Definition** | Text (JSON) | Yes | Complete conversation definition containing all steps and variables | `{"conversationId": "...", "steps": [...]}` |
| **Step JSON** | Text (JSON) | Yes | Initial step JSON template to be enhanced | `{"stepId": "...", "stepType": "..."}` |
| **Step Type** | Text | Yes | Type of conversation step to generate | "AskForInformation", "CallAPI", "StatusInform", etc. |
| **Options** | Text (JSON) | Yes | Configuration options including context variables and settings | `{"ContextVariable": "[...]", ...}` |
| **Previous Step ID** | Text | Yes | ID of the step that precedes this one in the conversation flow | "step_123" |

## Output Parameters

| Parameter | Type | Description | Example |
|-----------|------|-------------|---------|
| **Job Id** | Text | Unique identifier for the asynchronous job | "step_gen_a1b2c3d4-e5f6-7890-abcd-ef1234567890" |

## Validation Rules

| Rule | Description | Error Type | Error Message |
|------|-------------|------------|---------------|
| **Text-Centric LLM Required** | Text-Centric LLM dependency must be configured | INPUT_ERROR | "Text-Centric LLM is not configured. Please add a Text-Centric LLM dependency in the extension setup page" |
| **LLM Connection Test** | Text-Centric LLM must be accessible | SYSTEM_ERROR | "[Extension Name] > [LLM Name] [error message]" |
| **Query Required** | Query parameter must not be null or empty | INPUT_ERROR | "Query must not be null or empty" |
| **Conversation Definition Required** | Conversation Definition must be valid JSON | INPUT_ERROR | "conversationDefinition must not be null or empty" |
| **Step JSON Required** | Step JSON must be valid JSON | INPUT_ERROR | "conversationStepJson must not be null or empty" |
| **Options Required** | Options must be valid JSON | INPUT_ERROR | "options must not be null or empty" |
| **Step Type Required** | Step Type must be specified | INPUT_ERROR | "stepType must not be null or empty" |

## Error Handling

### INPUT_ERROR
**Cause**: Missing or invalid input parameters, or Text-Centric LLM not configured

**Resolution**:
- Verify all required parameters are provided
- Ensure Text-Centric LLM dependency is configured in extension setup
- Validate JSON format for Conversation Definition, Step JSON, and Options parameters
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
**Cause**: LLM connection test failed before job creation

**Resolution**:
- Verify Text-Centric LLM is properly configured
- Test LLM connection in extension diagnostics
- Check LLM service availability
- Review LLM extension logs for errors

**Example Error**:
```json
{
  "result": "ERROR",
  "error": {
    "exceptionType": "SYSTEM_ERROR",
    "message": "Studio AI > Claude LLM : Connection timeout"
  }
}
```

### Job Execution Errors
**Cause**: Error during asynchronous job execution

**Behavior**: Job status will be set to "FAILED" and original Step JSON will be returned

**Resolution**:
- Use [Get Job Result](pages/GetJobResult.md) to check job status
- Review extension logs for detailed error information
- Retry with simplified query or different parameters

## Usage Examples

### Example 1: Create Job for Complex Step Generation

**Input**:
```json
{
  "Query": "Create a multi-step validation process that checks email format, verifies domain, and sends confirmation code",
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
    "Job Id": "step_gen_a1b2c3d4-e5f6-7890-abcd-ef1234567890"
  }
}
```

**Next Step**: Use [Get Job Result](pages/GetJobResult.md) with the Job Id to retrieve the generated step JSON

### Example 2: Create Job for API Integration Step

**Input**:
```json
{
  "Query": "Call the payment gateway API to process credit card transaction with retry logic and error handling",
  "Conversation Definition": "{\"conversationId\": \"conv_456\", \"variables\": [{\"name\": \"cardNumber\", \"type\": \"Text\"}, {\"name\": \"amount\", \"type\": \"Number\"}]}",
  "Step JSON": "{\"stepId\": \"step_002\", \"stepType\": \"CallAPI\"}",
  "Step Type": "CallAPI",
  "Options": "{\"ContextVariable\": \"[{\\\"name\\\": \\\"cardNumber\\\", \\\"type\\\": \\\"Text\\\"}, {\\\"name\\\": \\\"amount\\\", \\\"type\\\": \\\"Number\\\"}]\"}",
  "Previous Step ID": "step_001"
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Job Id": "step_gen_b2c3d4e5-f6a7-8901-bcde-f12345678901"
  }
}
```

### Example 3: Polling for Job Completion

**Step 1**: Create job (as shown above)

**Step 2**: Poll for results using [Get Job Result](pages/GetJobResult.md)

```json
{
  "Job Id": "step_gen_a1b2c3d4-e5f6-7890-abcd-ef1234567890"
}
```

**Response (Pending)**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Status": "PENDING"
  }
}
```

**Response (Complete)**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Status": "COMPLETE",
    "Generated result": "{fully generated step JSON with all fields}"
  }
}
```

## Business Rules

1. **Immediate Return**: Request returns immediately with a Job ID, not waiting for generation to complete
2. **Job ID Format**: Job IDs are prefixed with "step_gen_" followed by a UUID
3. **Job Storage**: Jobs are stored in KeyValueStore for retrieval
4. **Auto Cleanup**: Completed and failed jobs are automatically removed when retrieved
5. **Pending Jobs Persist**: Pending jobs remain in storage until completion or failure
6. **Thread Safety**: Jobs execute in a separate thread pool with proper thread-local context
7. **Connection Pre-Check**: LLM connection is tested before creating the job
8. **Fallback on Failure**: If job fails, original Step JSON is stored as the result

## Limitations

- **Job Expiration**: Jobs expire after 7 days
- **No Progress Updates**: No percentage-based progress tracking
- **Single Retrieval**: Completed/failed jobs are deleted after first retrieval
- **No Job Cancellation**: Once created, jobs cannot be cancelled
- **Thread Pool Size**: Limited to 10 concurrent jobs (configured in ExecutorService)
- **No Job History**: No historical record of completed jobs

## Best Practices

1. **Poll Responsibly**: Don't poll too frequently; wait 2-5 seconds between polls
2. **Handle All Statuses**: Implement logic for PENDING, AWAITING_INPUT, COMPLETE, and FAILED statuses
3. **Store Job IDs**: Save Job IDs for later retrieval, especially for long-running operations
4. **Timeout Logic**: Implement client-side timeout if job doesn't complete within expected time
5. **Error Handling**: Always check job status and handle FAILED status appropriately
6. **Use for Complex Steps**: Reserve async jobs for complex steps that may take >10 seconds
7. **Test Connection First**: Verify LLM connection before creating multiple jobs

## Common Use Cases

1. **Complex Step Generation**: Generate steps with intricate logic that may take time
2. **Bulk Operations**: Create multiple steps asynchronously without blocking UI
3. **User Experience**: Provide responsive UI while step generation happens in background
4. **Long-Running Tasks**: Handle step generation that exceeds typical timeout limits
5. **Retry Scenarios**: Create new job if previous attempt failed

## Related Catalog Requests

- [Get Job Result](pages/GetJobResult.md) - Retrieve results from this job
- [Submit Answer to LLM Question](pages/SubmitAnswerToLLMQuestion.md) - Respond to AI questions during generation
- [Generate Step JSON](pages/GenerateStepJSON.md) - Synchronous version of this request
- [Generate Step Info](pages/GenerateStepInfo.md) - Generate titles and descriptions for existing steps

## Technical Implementation

### Service Class
- **Class**: `StudioGenerativeAIArea`
- **Method**: `generateStepJSONJob()`
- **Location**: `app.krista.extensions.ai.step_builder.catalog.StudioGenerativeAIArea`

### Key Components
1. **ExecutorService**: Thread pool with 10 threads for concurrent job execution
2. **AsyncDbService**: Manages job storage and retrieval using KeyValueStore
3. **AIAsyncJob**: Data structure containing job status, result, conversation history, and phase tracking
4. **ThreadLocalProxy**: Preserves thread-local context across async boundaries
5. **StepJSONService**: Performs actual step generation
6. **BiDirectionalStepGenerationHandler**: Manages the two-phase analysis and generation flow with user interaction

### Processing Flow
1. Validate Text-Centric LLM is configured
2. Test LLM connection (fail fast if unavailable)
3. Generate unique Job ID with "step_gen_" prefix
4. Clean up old completed jobs
5. Store initial job with PENDING status and original Step JSON
6. Submit job to ExecutorService thread pool
7. Return Job ID immediately
8. **Async Execution**:
   - Preserve thread-local context
   - Generate step JSON using StepJSONService (bi-directional: Analysis phase validates requirements, then Generation phase produces final JSON)
   - Update job status to COMPLETE with generated JSON
   - On error, update job status to FAILED with original JSON
   - Restore thread-local context

### Job Status Lifecycle
```
PENDING → AWAITING_INPUT (AI needs clarification or confirmation)
        → COMPLETE (success, no questions needed)
        → FAILED (error during generation)

AWAITING_INPUT → PENDING (after answer submitted via Submit Answer to LLM Question)

PENDING (after answer) → AWAITING_INPUT (AI asks another question)
                        → COMPLETE (generation finished)
                        → FAILED (error)
```

## Troubleshooting

### Issue: Job ID not found when polling

**Cause**: Job was already retrieved and deleted, or Job ID is incorrect

**Resolution**:
- Verify Job ID is correct
- Check if job was already retrieved (completed/failed jobs are deleted after retrieval)
- Ensure job was successfully created (check initial response)

### Issue: Job stuck in PENDING status

**Cause**: LLM is slow to respond, or job execution encountered an issue

**Resolution**:
- Wait longer (complex steps may take 30-60 seconds)
- Check extension logs for errors
- Verify LLM service is responding
- Consider creating a new job if timeout exceeded

### Issue: Job immediately returns FAILED status

**Cause**: Error during step generation (invalid parameters, LLM error, etc.)

**Resolution**:
- Review extension logs for detailed error message
- Verify all input parameters are valid
- Check LLM service connectivity
- Ensure conversation definition is well-formed
- Try with simplified query

### Issue: "Connection timeout" error when creating job

**Cause**: LLM connection test failed before job creation

**Resolution**:
- Test LLM connection in extension diagnostics
- Verify LLM extension is properly configured
- Check network connectivity to LLM service
- Review LLM extension logs

## See Also

- [Get Job Result](pages/GetJobResult.md) - Retrieve results from asynchronous jobs
- [Generate Step JSON](pages/GenerateStepJSON.md) - Synchronous step generation
- [Extension Configuration](pages/ExtensionConfiguration.md) - Configure Text-Centric LLM
- [Home](../README.md) - Extension overview and documentation index

