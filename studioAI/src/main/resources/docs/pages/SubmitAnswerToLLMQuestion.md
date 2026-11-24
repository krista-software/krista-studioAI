# Submit Answer to LLM Question

## Overview

The **Submit Answer to LLM Question** catalog request allows you to respond to questions asked by the AI during asynchronous step generation. When a [Generate Step JSON Job](pages/GenerateStepJSONJob.md) enters the **AWAITING_INPUT** status, it means the AI needs additional information or confirmation before proceeding. Use this request to provide your answer and resume the generation process.

This is part of the bi-directional step generation flow, where the AI may ask clarifying questions or request confirmation of its understanding before generating the final step JSON.

## Request Details

| Property | Value |
|----------|-------|
| **Catalog Request Name** | Submit Answer to LLM Question |
| **Area** | Studio Generative AI |
| **Type** | CHANGE_SYSTEM |
| **Retry Support** | Yes |

## Input Parameters

| Parameter | Type | Required | Description | Example |
|-----------|------|----------|-------------|---------|
| **Job Id** | Text | Yes | The unique job identifier from Generate Step JSON Job that is in AWAITING_INPUT status | "step_gen_a1b2c3d4-e5f6-7890-abcd-ef1234567890" |
| **Answer** | Text | Yes | Your response to the AI's question or confirmation of its summary | "Yes, use the email field for validation" |

## Output Parameters

| Parameter | Type | Description | Example |
|-----------|------|-------------|---------|
| **Status** | Text | Result of submitting the answer | "SUCCESS" |
| **Job Id** | Text | The same Job ID for reference | "step_gen_a1b2c3d4-e5f6-7890-abcd-ef1234567890" |

## Validation Rules

| Rule | Description | Error Type | Error Message |
|------|-------------|------------|---------------|
| **Primary LLM Required** | Primary LLM must be configured | INPUT_ERROR | "Primary LLM is not configured. Please configure Primary LLM and API Key in the StudioAI extension setup page." |
| **Job Id Required** | Job Id must not be null or empty | INPUT_ERROR | "Job Id must not be null or empty" |
| **Answer Required** | Answer must not be null or empty | INPUT_ERROR | "Answer must not be null or empty" |
| **Job Must Exist** | Job must exist in the system | SYSTEM_ERROR | "Job not found: [jobId]" |
| **Job Must Be Awaiting Input** | Job must be in AWAITING_INPUT status | SYSTEM_ERROR | "Job is not awaiting input. Current status: [status]" |
| **Job Must Not Be Expired** | Job must not be older than 7 days | SYSTEM_ERROR | "Job has expired. Please retry the step generation request." |

## Error Handling

### INPUT_ERROR
**Cause**: Missing required parameters or Primary LLM not configured

**Resolution**:
- Provide a valid Job Id from a Generate Step JSON Job response
- Provide a non-empty Answer
- Ensure Primary LLM is configured in extension setup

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
**Cause**: Job not found, not in correct status, or expired

**Resolution**:
- Verify the Job Id is correct
- Check that the job is in AWAITING_INPUT status using [Get Job Result](pages/GetJobResult.md)
- If job has expired (older than 7 days), create a new job using [Generate Step JSON Job](pages/GenerateStepJSONJob.md)

**Example Error**:
```json
{
  "result": "ERROR",
  "error": {
    "exceptionType": "SYSTEM_ERROR",
    "message": "Job is not awaiting input. Current status: PENDING"
  }
}
```

## Usage Examples

### Example 1: Answer a Clarifying Question

The AI asked: "Which entity should I use for the student data - 'Student' or 'StudentRecord'?"

**Input**:
```json
{
  "Job Id": "step_gen_a1b2c3d4-e5f6-7890-abcd-ef1234567890",
  "Answer": "Use the Student entity"
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Status": "SUCCESS",
    "Job Id": "step_gen_a1b2c3d4-e5f6-7890-abcd-ef1234567890"
  }
}
```

**Next Step**: Poll [Get Job Result](pages/GetJobResult.md) — the job will continue processing and may return COMPLETE, PENDING, or another AWAITING_INPUT status.

### Example 2: Confirm an Analysis Summary

The AI provided a summary: "I will create a Manage Info step that creates a text variable 'customerName' with the value from the firstName and lastName fields."

**Input**:
```json
{
  "Job Id": "step_gen_b2c3d4e5-f6a7-8901-bcde-f12345678901",
  "Answer": "Yes, that is correct"
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Status": "SUCCESS",
    "Job Id": "step_gen_b2c3d4e5-f6a7-8901-bcde-f12345678901"
  }
}
```

### Example 3: Complete Bi-Directional Workflow

```
Step 1: Create async job
   → Call Generate Step JSON Job
   → Returns Job Id

Step 2: Poll for status
   → Call Get Job Result with Job Id
   → Returns AWAITING_INPUT with Question: "Should I include email validation?"

Step 3: Submit answer
   → Call Submit Answer to LLM Question with "Yes, validate email format"
   → Returns SUCCESS

Step 4: Poll again
   → Call Get Job Result with Job Id
   → Returns AWAITING_INPUT with Summary: "I will create an Ask step that collects email with format validation"

Step 5: Confirm summary
   → Call Submit Answer to LLM Question with "Confirmed"
   → Returns SUCCESS

Step 6: Poll for final result
   → Call Get Job Result with Job Id
   → Returns COMPLETE with generated step JSON
```

## Business Rules

1. **Resumes Processing**: After submitting an answer, the job returns to PENDING status and continues processing in the background
2. **Immediate Return**: This request returns immediately after submitting the answer — use [Get Job Result](pages/GetJobResult.md) to check progress
3. **Multi-Turn Support**: The AI may ask multiple questions before finalizing — the job can enter AWAITING_INPUT multiple times
4. **Confirmation Flow**: After the AI presents a summary, your confirmation triggers the final generation phase
5. **Job Expiration**: Jobs expire after 7 days — expired jobs cannot accept answers
6. **Status Transition**: Submitting an answer changes the job status from AWAITING_INPUT back to PENDING

## Limitations

- **No Answer Revision**: Once an answer is submitted, it cannot be modified
- **Single Answer**: Only one answer can be submitted at a time per job
- **No Question Retrieval**: The question text must be obtained from [Get Job Result](pages/GetJobResult.md) before calling this request
- **Job Must Be Active**: Cannot submit answers to completed, failed, or expired jobs

## Best Practices

1. **Check Status First**: Always verify the job is in AWAITING_INPUT status before submitting an answer
2. **Read the Question**: Retrieve the question from Get Job Result before providing your answer
3. **Be Specific**: Provide clear, specific answers to help the AI generate accurate step JSON
4. **Handle Multiple Rounds**: Be prepared for multiple question-answer cycles in complex step generation
5. **Monitor Expiration**: Submit answers promptly to avoid job expiration (7-day limit)
6. **Poll After Submitting**: Always poll Get Job Result after submitting to track the next status

## Common Use Cases

1. **Clarification**: Answer AI questions about ambiguous step requirements
2. **Confirmation**: Confirm the AI's understanding of your requirements before final generation
3. **Entity Selection**: Specify which entity or field to use when multiple options exist
4. **Requirement Refinement**: Provide additional details to refine the step configuration

## Related Catalog Requests

- [Generate Step JSON Job](pages/GenerateStepJSONJob.md) - Create the asynchronous job that may require answers
- [Get Job Result](pages/GetJobResult.md) - Check job status and retrieve questions
- [Generate Step JSON](pages/GenerateStepJSON.md) - Synchronous step generation (no questions asked)

## Technical Implementation

### Service Class
- **Class**: `StudioGenerativeAIArea`
- **Method**: `submitAnswerToLLMQuestion()`
- **Location**: `app.krista.extensions.ai.studio_ai.catalog.StudioGenerativeAIArea`

### Key Components
1. **AsyncDbService**: Manages job storage and retrieval
2. **BiDirectionalStepGenerationHandler**: Continues the analysis phase with the user's answer
3. **AIAsyncJob**: Job data structure with conversation history and status

### Processing Flow
1. Validate Primary LLM is configured
2. Validate Job Id and Answer are provided
3. Retrieve job from storage
4. Verify job exists, is in AWAITING_INPUT status, and is not expired
5. Set job status back to PENDING
6. Submit answer to BiDirectionalStepGenerationHandler for continued processing in background
7. Return SUCCESS immediately

### Integration with Bi-Directional Flow
The submit answer request integrates with the two-phase bi-directional step generation:

- **Phase 1 (Analysis)**: The AI analyzes the query, may ask questions (AWAITING_INPUT), and eventually produces a confirmed summary
- **Phase 2 (Generation)**: After confirmation, the AI generates the final step JSON

Your answers are added to the conversation history and sent back to the AI to continue the analysis phase.

## Troubleshooting

### Issue: "Job not found" error

**Cause**: Job Id doesn't exist in storage

**Resolution**:
- Verify the Job Id is correct
- Check if the job has already completed or failed (completed/failed jobs are removed after retrieval)
- Create a new job if needed

### Issue: "Job is not awaiting input" error

**Cause**: Job is in a different status (PENDING, COMPLETE, or FAILED)

**Resolution**:
- Use [Get Job Result](pages/GetJobResult.md) to check the current job status
- If PENDING, wait for the job to reach AWAITING_INPUT status
- If COMPLETE or FAILED, the job has already finished

### Issue: "Job has expired" error

**Cause**: Job is older than 7 days

**Resolution**:
- Create a new job using [Generate Step JSON Job](pages/GenerateStepJSONJob.md) with the same parameters
- Submit answers promptly to avoid expiration

## See Also

- [Generate Step JSON Job](pages/GenerateStepJSONJob.md) - Create asynchronous jobs
- [Get Job Result](pages/GetJobResult.md) - Check job status and retrieve questions
- [Extension Configuration](pages/ExtensionConfiguration.md) - Configure Primary LLM
- [Home](../README.md) - Extension overview and documentation index
