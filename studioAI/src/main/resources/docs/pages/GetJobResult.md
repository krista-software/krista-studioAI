# Get Job Result

## Overview

The **Get Job Result** catalog request retrieves the status and result of an asynchronous job created by [Generate Step JSON Job](pages/GenerateStepJSONJob.md). This request allows you to poll for job completion and retrieve the generated step JSON when ready.

Jobs can have four statuses: **PENDING** (still processing), **AWAITING_INPUT** (AI needs your response), **COMPLETE** (successfully finished), or **FAILED** (encountered an error). Completed and failed jobs are automatically deleted after retrieval. Jobs expire after 7 days.

## Request Details

| Property | Value |
|----------|-------|
| **Catalog Request Name** | Get Job Result |
| **Area** | Studio Generative AI |
| **Type** | QUERY_SYSTEM |
| **Retry Support** | Yes |

## Input Parameters

| Parameter | Type | Required | Description | Example |
|-----------|------|----------|-------------|---------|
| **Job Id** | Text | Yes | Unique identifier returned by Generate Step JSON Job | "step_gen_a1b2c3d4-e5f6-7890-abcd-ef1234567890" |

## Output Parameters

| Parameter | Type | Description | Example |
|-----------|------|-------------|---------|
| **Status** | Text | Current status of the job | "PENDING", "AWAITING_INPUT", "COMPLETE", or "FAILED" |
| **Generated result** | Text (JSON) | Generated step JSON (only returned for COMPLETE status) | `{"stepId": "...", "title": "...", ...}` |
| **Question** | Text | Question or confirmation message from the AI (only returned for AWAITING_INPUT status) | "Which entity should I use for the student data?" |
| **Error** | Text | Error message describing what went wrong (only returned for FAILED status) | "LLM service connection timeout" |

## Validation Rules

| Rule | Description | Error Type | Error Message |
|------|-------------|------------|---------------|
| **Text-Centric LLM Required** | Text-Centric LLM dependency must be configured | INPUT_ERROR | "Text-Centric LLM is not configured. Please add a Text-Centric LLM dependency in the extension setup page" |
| **Job Id Required** | Job Id parameter must not be null or empty | INPUT_ERROR | "Job Id must not be null or empty" |

## Error Handling

### INPUT_ERROR
**Cause**: Missing Job Id parameter or Text-Centric LLM not configured

**Resolution**:
- Provide valid Job Id from Generate Step JSON Job response
- Ensure Text-Centric LLM dependency is configured in extension setup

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

### Job Not Found
**Cause**: Job Id doesn't exist in storage (already retrieved or never created)

**Behavior**: Returns FAILED status with null result

**Resolution**:
- Verify Job Id is correct
- Check if job was already retrieved (completed/failed jobs are deleted after first retrieval)
- Ensure job was successfully created

**Example Response**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Status": "FAILED",
    "Generated result": null
  }
}
```

### Exception During Retrieval
**Cause**: Unexpected error accessing job storage

**Behavior**: Returns FAILED status with null result

**Resolution**:
- Check extension logs for detailed error information
- Verify KeyValueStore is functioning properly
- Retry the request

## Usage Examples

### Example 1: Poll for Pending Job

**Input**:
```json
{
  "Job Id": "step_gen_a1b2c3d4-e5f6-7890-abcd-ef1234567890"
}
```

**Output (Job Still Processing)**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Status": "PENDING",
    "Generated result": "{\"stepId\": \"step_001\", \"stepType\": \"AskForInformation\"}"
  }
}
```

**Action**: Wait 2-5 seconds and poll again

### Example 2: Retrieve Completed Job

**Input**:
```json
{
  "Job Id": "step_gen_a1b2c3d4-e5f6-7890-abcd-ef1234567890"
}
```

**Output (Job Complete)**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Status": "COMPLETE",
    "Generated result": "{\"stepId\": \"step_001\", \"stepType\": \"AskForInformation\", \"title\": \"Collect User Email\", \"variable\": \"userEmail\", \"variableType\": \"Email\", \"prompt\": \"Please provide your email address\", \"validation\": {\"required\": true, \"format\": \"email\"}}"
  }
}
```

**Note**: Job is automatically deleted after this retrieval. Subsequent requests with the same Job Id will return FAILED status.

### Example 3: Job Awaiting Input

**Input**:
```json
{
  "Job Id": "step_gen_a1b2c3d4-e5f6-7890-abcd-ef1234567890"
}
```

**Output (AI Needs Your Response)**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Status": "AWAITING_INPUT",
    "Question": "Which entity should I use for the student data - 'Student' or 'StudentRecord'?"
  }
}
```

**Action**: Use [Submit Answer to LLM Question](pages/SubmitAnswerToLLMQuestion.md) to provide your response, then continue polling.

### Example 4: Retrieve Failed Job

**Input**:
```json
{
  "Job Id": "step_gen_b2c3d4e5-f6a7-8901-bcde-f12345678901"
}
```

**Output (Job Failed)**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Status": "FAILED",
    "Error": "LLM service connection timeout"
  }
}
```

**Note**: Job is automatically deleted after this retrieval.

### Example 5: Expired Job

**Input**:
```json
{
  "Job Id": "step_gen_c3d4e5f6-a7b8-9012-cdef-234567890123"
}
```

**Output (Job Expired)**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Status": "FAILED",
    "Error": "Job has expired. Please retry the step generation request."
  }
}
```

### Example 6: Complete Polling Workflow with Bi-Directional Flow

```javascript
// Step 1: Create job
const createResponse = await generateStepJSONJob({
  Query: "Ask user for email address",
  "Conversation Definition": conversationDef,
  "Step JSON": initialStepJson,
  "Step Type": "AskForInformation",
  Options: options,
  "Previous Step ID": "step_000"
});

const jobId = createResponse.outputs["Job Id"];

// Step 2: Poll for completion
let status = "PENDING";
let result = null;
let attempts = 0;
const maxAttempts = 20; // 20 attempts * 3 seconds = 60 seconds max

while ((status === "PENDING" || status === "AWAITING_INPUT") && attempts < maxAttempts) {
  await sleep(3000); // Wait 3 seconds

  const pollResponse = await getJobResult({ "Job Id": jobId });
  status = pollResponse.outputs.Status;

  if (status === "AWAITING_INPUT") {
    // AI is asking a question — submit an answer
    const question = pollResponse.outputs.Question;
    console.log("AI asks:", question);
    const userAnswer = await getUserInput(question); // Get user's response
    await submitAnswerToLLMQuestion({ "Job Id": jobId, "Answer": userAnswer });
    status = "PENDING"; // Will continue polling
  }

  attempts++;
}

// Step 3: Handle result
const finalResponse = await getJobResult({ "Job Id": jobId });
if (finalResponse.outputs.Status === "COMPLETE") {
  console.log("Step generated successfully:", finalResponse.outputs["Generated result"]);
} else if (finalResponse.outputs.Status === "FAILED") {
  console.error("Step generation failed:", finalResponse.outputs.Error);
} else {
  console.error("Job timed out after 60 seconds");
}
```

## Business Rules

1. **Single Retrieval**: Completed and failed jobs are deleted after first retrieval
2. **Pending Jobs Persist**: Jobs with PENDING or AWAITING_INPUT status remain in storage for subsequent polls
3. **Automatic Cleanup**: No manual cleanup needed for completed/failed jobs
4. **Null Safety**: If job not found, returns FAILED status with null result
5. **Job Expiration**: Jobs expire after 7 days and are automatically removed — returns FAILED with expiration message
6. **Thread-Safe**: Job retrieval is thread-safe and can be called concurrently
7. **AWAITING_INPUT**: When the AI needs clarification or confirmation, the job enters AWAITING_INPUT status with the question in the Question output field

## Limitations

- **Single Retrieval Only**: Cannot retrieve the same completed/failed job twice
- **No Job History**: No record of jobs after they are deleted
- **No Progress Indication**: No percentage-based progress tracking
- **No Job Metadata**: Cannot retrieve job creation time, parameters, or other metadata
- **No Job Listing**: Cannot list all jobs or query jobs by criteria
- **7-Day Expiration**: Jobs older than 7 days are automatically expired

## Best Practices

1. **Polling Interval**: Wait 2-5 seconds between polls to avoid excessive requests
2. **Timeout Logic**: Implement maximum polling attempts (e.g., 20 attempts = 60 seconds)
3. **Handle All Statuses**: Implement logic for PENDING, AWAITING_INPUT, COMPLETE, and FAILED statuses
4. **Store Results**: Save generated step JSON immediately upon COMPLETE status
5. **Retry on Failure**: Consider creating a new job if status is FAILED
6. **Exponential Backoff**: Optionally increase polling interval over time (e.g., 2s, 3s, 5s, 8s)
7. **Error Handling**: Handle null results and missing jobs gracefully

## Common Use Cases

1. **Asynchronous Step Generation**: Poll for completion of long-running step generation
2. **UI Progress Indicators**: Show loading state while job is PENDING
3. **Batch Processing**: Poll multiple jobs in parallel
4. **Retry Logic**: Check if job failed and create new job if needed
5. **Job Monitoring**: Track job completion rates and failure rates

## Related Catalog Requests

- [Generate Step JSON Job](pages/GenerateStepJSONJob.md) - Create asynchronous step generation job
- [Submit Answer to LLM Question](pages/SubmitAnswerToLLMQuestion.md) - Respond to AI questions during generation
- [Generate Step JSON](pages/GenerateStepJSON.md) - Synchronous step generation alternative

## Technical Implementation

### Service Class
- **Class**: `StudioGenerativeAIArea`
- **Method**: `getJobResult()`
- **Location**: `app.krista.extensions.ai.step_builder.catalog.StudioGenerativeAIArea`

### Key Components
1. **AsyncDbService**: Manages job storage and retrieval using KeyValueStore
2. **AIAsyncJob**: Data structure containing job status and result
3. **AsyncJobStatus**: Enum with values PENDING, AWAITING_INPUT, COMPLETE, FAILED

### Processing Flow
1. Validate Primary LLM is configured
2. Get AsyncDbService instance
3. Check if job exists in storage
4. Check if job has expired (older than 7 days) — if expired, remove and return FAILED with expiration message
5. If job exists:
   - Retrieve AIAsyncJob object
   - Get job status
   - **If COMPLETE**: Delete job from storage, return COMPLETE status with Generated result
   - **If PENDING**: Keep job in storage, return PENDING status
   - **If AWAITING_INPUT**: Keep job in storage, return AWAITING_INPUT status with Question
   - **If FAILED**: Delete job from storage, return FAILED status with Error message
6. If job doesn't exist: Return FAILED status with null result
7. On exception: Return FAILED status with null result

### Job Status Handling

```
PENDING        → Keep in storage, return PENDING status
AWAITING_INPUT → Keep in storage, return Question field
COMPLETE       → Delete from storage, return Generated result
FAILED         → Delete from storage, return Error message
EXPIRED        → Delete from storage, return FAILED with expiration message
NOT_FOUND      → Return FAILED with null
```

## Troubleshooting

### Issue: Always returns FAILED status with null result

**Cause**: Job Id doesn't exist or was already retrieved

**Resolution**:
- Verify Job Id is correct (check for typos)
- Ensure job was successfully created (check Generate Step JSON Job response)
- Check if job was already retrieved (completed/failed jobs are deleted after first retrieval)
- Create a new job if needed

### Issue: Job stuck in PENDING status for long time

**Cause**: LLM is slow to respond, or job execution encountered an issue

**Resolution**:
- Continue polling (complex steps may take 30-60 seconds)
- Check extension logs for errors or warnings
- Verify LLM service is responding normally
- Implement timeout logic (e.g., stop polling after 60 seconds)
- Consider creating a new job if timeout exceeded

### Issue: Job returns FAILED status immediately

**Cause**: Error occurred during job execution

**Resolution**:
- Review extension logs for detailed error message
- Check if LLM service was available during job execution
- Verify input parameters were valid
- Create a new job with corrected parameters

### Issue: Cannot retrieve job second time

**Cause**: Completed and failed jobs are automatically deleted after first retrieval

**Resolution**:
- Store the result from the first retrieval
- This is expected behavior (not a bug)
- Create a new job if you need to regenerate the step

### Issue: Job returns AWAITING_INPUT but no question is shown

**Cause**: The Question output field may be empty or the client is not reading it

**Resolution**:
- Check the `Question` field in the output (not `Generated result`)
- Use [Submit Answer to LLM Question](pages/SubmitAnswerToLLMQuestion.md) to respond
- If Question is empty, check extension logs for issues

### Issue: Job expired

**Cause**: Job is older than 7 days

**Resolution**:
- Create a new job using [Generate Step JSON Job](pages/GenerateStepJSONJob.md) with the same parameters
- Respond to AWAITING_INPUT prompts promptly to avoid expiration

## See Also

- [Generate Step JSON Job](pages/GenerateStepJSONJob.md) - Create asynchronous jobs
- [Submit Answer to LLM Question](pages/SubmitAnswerToLLMQuestion.md) - Respond to AI questions
- [Generate Step JSON](pages/GenerateStepJSON.md) - Synchronous alternative
- [Extension Configuration](pages/ExtensionConfiguration.md) - Configure dependencies
- [Home](../README.md) - Extension overview and documentation index

