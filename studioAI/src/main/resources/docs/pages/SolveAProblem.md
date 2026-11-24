# Solve A Problem

## Overview

The **Solve A Problem** catalog request uses AI to generate outputs based on a problem statement, input variables, and expected output specifications. This powerful request can process text and image inputs, perform complex reasoning, and return structured JSON responses with confidence scores.

This is the most flexible catalog request in the Studio AI extension, capable of handling a wide variety of problem-solving scenarios from data transformation to image analysis.

## Request Details

| Property | Value |
|----------|-------|
| **Catalog Request Name** | Solve A Problem |
| **Area** | Studio Generative AI |
| **Type** | QUERY_SYSTEM |
| **Retry Support** | Yes |

## Input Parameters

| Parameter | Type | Required | Description | Example |
|-----------|------|----------|-------------|---------|
| **Query** | Text | Yes | Problem statement describing what needs to be solved (can include `<variable>` tags) | "Calculate the age of `<variable>person</variable>` born on `<variable>dob</variable>`" |
| **Input Variables** | Text (JSON Array) | Yes | Array of input variable objects with aiContextVariable and value | `[{"aiContextVariable": {"name": "person", "fieldType": "Person"}, "value": "John Doe"}]` |
| **Expected Outputs** | Text (JSON Array) | Yes | Array of expected output specifications with aiContextVariable and optional instruction | `[{"aiContextVariable": {"name": "age", "fieldType": "Number"}, "instruction": "Calculate in years"}]` |

### Input Variable Object Structure

Each input variable object contains:

| Property | Type | Required | Description | Example |
|----------|------|----------|-------------|---------|
| **aiContextVariable** | Object | Yes | Variable definition with name and fieldType | `{"name": "customerName", "fieldType": "Person"}` |
| **value** | Any | Yes | Actual value of the variable | "John Doe", 42, `{"fileName": "image.png", "mediaId": "123"}` |

### Expected Output Object Structure

Each expected output object contains:

| Property | Type | Required | Description | Example |
|----------|------|----------|-------------|---------|
| **aiContextVariable** | Object | Yes | Variable definition with name and fieldType | `{"name": "result", "fieldType": "Text"}` |
| **instruction** | String | No | Additional instructions for generating this output | "Format as currency", "Round to 2 decimals" |
| **operationType** | String | No | Type of operation (e.g., "TRANSFORM", "ANALYZE") | "TRANSFORM" |

## Output Parameters

| Parameter | Type | Description | Example |
|-----------|------|-------------|---------|
| **Generated response** | Text (JSON Object) | JSON object containing outputVariables, confidenceScore, and explanation | See examples below |

### Output Format

```json
{
  "outputVariables": [
    {
      "name": "variable_name",
      "type": "field_type",
      "value": actual_value
    }
  ],
  "confidenceScore": 85,
  "explanation": "Explanation of how the result was generated"
}
```

## Validation Rules

| Rule | Description | Error Type | Error Message |
|------|-------------|------------|---------------|
| **Text-Centric LLM Required** | Text-Centric LLM dependency must be configured | INPUT_ERROR | "Required LLM dependency is missing. Please configure the Text-Centric LLM in the 'Studio AI' extension setup page and verify the connection in the Diagnostics tab" |
| **Query Required** | Query must not be null (can be empty string) | SYSTEM_ERROR | "Query is required" |
| **Input Variables Required** | Input Variables must be valid JSON array | SYSTEM_ERROR | "Invalid Input Variables format" |
| **Expected Outputs Required** | Expected Outputs must be valid JSON array | SYSTEM_ERROR | "Invalid Expected Outputs format" |
    | **Token Limit** | Total prompt size must not exceed the model's safe context limit (50% of actual context window — see Input Size Constraints below) | INPUT_ERROR | "Input size exceeds the maximum limit. The largest component is: [part]. Please reduce the size by simplifying the query, removing unnecessary input variables, or splitting into multiple requests" |

## Error Handling

### INPUT_ERROR
**Cause**: Text-Centric LLM not configured

**Resolution**:
- Navigate to extension setup page
- Configure Text-Centric LLM dependency
- Test connection in diagnostics tab
- Retry problem solving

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

### SYSTEM_ERROR
**Cause**: Invalid JSON, LLM service failure, token limit exceeded, or unexpected error

**Resolution**:
- Verify Input Variables and Expected Outputs are valid JSON arrays
- Check LLM service connectivity
- Reduce input size if token limit exceeded
- Review extension logs for detailed error information

**Example Error**:
```json
{
  "result": "ERROR",
  "error": {
    "exceptionType": "INPUT_ERROR",
    "message": "Input size exceeds the maximum limit. The largest component is: Input Variables. Please reduce the size by simplifying the query, removing unnecessary input variables, or splitting into multiple requests"
  },
  "outputs": {
    "errorMessage": "[error details]"
  }
}
```

## Usage Examples

### Example 1: Calculate Age from Date of Birth

**Input**:
```json
{
  "Query": "Calculate the age of <variable>person</variable> born on <variable>dob</variable> as of today",
  "Input Variables": "[{\"aiContextVariable\":{\"name\":\"person\",\"fieldType\":\"Person\"},\"value\":\"John Doe\"},{\"aiContextVariable\":{\"name\":\"dob\",\"fieldType\":\"Date\"},\"value\":\"01-01-1990 00:00:00\"}]",
  "Expected Outputs": "[{\"aiContextVariable\":{\"name\":\"age\",\"fieldType\":\"Number\"},\"instruction\":\"Calculate age in years\"}]"
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Generated response": "{\"outputVariables\":[{\"name\":\"age\",\"type\":\"Number\",\"value\":35}],\"confidenceScore\":95,\"explanation\":\"Calculated age based on date of birth 01-01-1990 and current date\"}"
  }
}
```

### Example 2: Analyze Image Content

**Input**:
```json
{
  "Query": "Analyze the image <variable>productImage</variable> and describe what you see",
  "Input Variables": "[{\"aiContextVariable\":{\"name\":\"productImage\",\"fieldType\":\"File\"},\"value\":{\"fileName\":\"product.png\",\"extension\":\"png\",\"mediaId\":\"abc123\",\"length\":50000}}]",
  "Expected Outputs": "[{\"aiContextVariable\":{\"name\":\"description\",\"fieldType\":\"Text\"}}]"
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Generated response": "{\"outputVariables\":[{\"name\":\"description\",\"type\":\"Text\",\"value\":\"The image shows a blue laptop computer on a white desk with a coffee mug nearby\"}],\"confidenceScore\":90,\"explanation\":\"Analyzed image content using vision model\"}"
  }
}
```

### Example 3: Transform Data Format

**Input**:
```json
{
  "Query": "Convert the price <variable>price</variable> from <variable>fromCurrency</variable> to <variable>toCurrency</variable>",
  "Input Variables": "[{\"aiContextVariable\":{\"name\":\"price\",\"fieldType\":\"Currency\"},\"value\":100.00},{\"aiContextVariable\":{\"name\":\"fromCurrency\",\"fieldType\":\"Text\"},\"value\":\"USD\"},{\"aiContextVariable\":{\"name\":\"toCurrency\",\"fieldType\":\"Text\"},\"value\":\"EUR\"}]",
  "Expected Outputs": "[{\"aiContextVariable\":{\"name\":\"convertedPrice\",\"fieldType\":\"Currency\"},\"instruction\":\"Use current exchange rates\"}]"
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Generated response": "{\"outputVariables\":[{\"name\":\"convertedPrice\",\"type\":\"Currency\",\"value\":92.50}],\"confidenceScore\":85,\"explanation\":\"Converted 100.00 USD to EUR using approximate exchange rate of 0.925\"}"
  }
}
```

### Example 4: Extract Information from Text

**Input**:
```json
{
  "Query": "Extract the customer name, email, and phone number from <variable>message</variable>",
  "Input Variables": "[{\"aiContextVariable\":{\"name\":\"message\",\"fieldType\":\"Paragraph\"},\"value\":\"Hi, I'm Sarah Johnson. You can reach me at sarah.j@example.com or call me at (555) 123-4567.\"}]",
  "Expected Outputs": "[{\"aiContextVariable\":{\"name\":\"customerName\",\"fieldType\":\"Person\"}},{\"aiContextVariable\":{\"name\":\"email\",\"fieldType\":\"Email\"}},{\"aiContextVariable\":{\"name\":\"phone\",\"fieldType\":\"Phone\"}}]"
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Generated response": "{\"outputVariables\":[{\"name\":\"customerName\",\"type\":\"Person\",\"value\":\"Sarah Johnson\"},{\"name\":\"email\",\"type\":\"Email\",\"value\":\"sarah.j@example.com\"},{\"name\":\"phone\",\"type\":\"Phone\",\"value\":\"(555) 123-4567\"}],\"confidenceScore\":100,\"explanation\":\"Extracted contact information from the provided message\"}"
  }
}
```

## Input Size Constraints

### The 50% Rule

Solve a Problem only uses **50% of the model's actual context window** as the safe input limit. This is enforced in `TokenCounter.getContextLimit()`.

| Model | Actual Context Window | Safe Input Limit (50%) |
|-------|----------------------|------------------------|
| Claude Sonnet | 200,000 tokens | 100,000 tokens |
| GPT-4.1 | 1,000,000 tokens | 500,000 tokens |

**Why only 50%?** The reserved half covers:

1. **System prompt and instructions** — The system prompt, examples file, and data-size guidance all consume tokens that are not part of your data.
2. **Token estimation variance** — Claude token counts are estimated using a ~3-4 characters per token heuristic. The actual tokeniser may produce a different count. The 50% buffer absorbs that variance.

### Hallucination Risk with Large Inputs

> **Warning**: The larger the input data, the higher the chance of LLM hallucination. If your input is large, expect reduced accuracy and potential for fabricated or incorrect values in the output.

As input size grows, LLMs are more likely to hallucinate (generate incorrect or fabricated content). This happens because:

- **Lost in the middle** — Facts near the middle of a long context are recalled less reliably than facts at the beginning or end.
- **Inconsistent processing** — For bulk transformations, the LLM may apply slightly different logic to items deep in the dataset than to items near the top.
- **Compounding risk** — Large input + large output maximises the span the model must maintain coherent attention across.

This is why the adaptive prompting strategy exists. When the expected **output** is large, the LLM generates a JavaScript script to produce the output instead of writing the data directly:
- The script is only for **output generation** — the full input data is still sent to the LLM as-is (not via script).
- Scripts are deterministic and verifiable — the same script run against the same input always produces the same result.
- The LLM only needs to understand the transformation **logic**, not process every data item individually.
- Output quality **does not degrade** with input size when using scripts.

The 50% context window limit further reduces hallucination risk by ensuring the model is never overwhelmed with too much input context.

## Business Rules

1. **Variable References**: Use `<variable>variableName</variable>` tags in Query to reference input variables
2. **Image Processing**: File and Camera field types are processed as images (PNG, JPG, JPEG, GIF, WEBP supported)
3. **Unsupported Files**: Non-image files are ignored and listed in ignored files explanation
4. **Date Handling**: Date/Time fields are converted to epoch milliseconds in output
5. **Confidence Score**: Calculated based on LLM confidence and percentage of expected outputs generated
6. **Token Limit**: Model-specific — 50% of actual context window (see Input Size Constraints above)
7. **Image Token Estimation**: Images consume tokens based on size (estimated for limit checking)
8. **Empty Query**: Query can be empty string if problem is fully described in expected outputs
9. **MessageTemplate Tags**: `<messageTemplate>` tags are automatically removed from query

## Limitations

### General
- **Token Limit**: 50% of model context window (100K tokens for Claude, 500K for GPT-4.1)
- **Hallucination on Large Inputs**: Output quality degrades as input size increases — mitigated by adaptive script strategy (see Input Size Constraints)
- **Image Formats**: Only PNG, JPG, JPEG, GIF, WEBP images supported
- **File Size**: Large files may exceed token limits
- **LLM Dependency**: Quality and accuracy depend on Text-Centric LLM capabilities
- **No Real-Time Data**: LLM cannot access real-time information (e.g., current exchange rates, weather)
- **Confidence Score**: Adjusted based on percentage of expected outputs successfully generated
- **Complex Reasoning**: Very complex multi-step reasoning may produce lower confidence scores

### Large Input Handling — Script Path
When the system generates a script from a data sample:
- **Rare data patterns may be missed** — A special character (`/`, `@`, `—`) that appears in only 1 of 5,000 rows may not be in the sample. The script won't handle it. Tip: be specific — "Remove all non-alphanumeric characters" works better than "Clean up the data"
- **Data cleaning may be incomplete** — Script removes characters it saw in the sample but may miss others in the full dataset
- **Type variations may not be handled** — If a field is a number in most rows but a string in some, the script may not handle both types

### Large Input Handling — AI Judgment Tasks
- **AI judgment on large data is not supported** — Tasks requiring AI analysis on each item (sentiment analysis, categorization, subjective classification) cannot be processed automatically for large datasets. The system will show an error asking the user to reduce the number of items. Data transformation tasks (extract, clean, format, calculate) work with any size via script generation.

### Large Input Handling — Not Supported
- **Large non-list variables** — A single text/paragraph variable that exceeds the context limit (e.g., a 500KB document) cannot be sampled
- **Image/file lists** — Lists of images cannot be automatically processed. The system supports up to 10 images per request

### What Works Well with Large Inputs

| Task Type | Path Used | Expected Quality |
|-----------|-----------|-----------------|
| Extract/map fields from each item | Script | Excellent |
| Format/normalize data (dates, currencies) | Script | Excellent |
| Filter items by a condition | Script | Excellent |
| Math operations (sum, count, percentage) | Script | Excellent |
| Sentiment analysis per item | Not supported for large data | Reduce the number of items |
| Categorization per item | Not supported for large data | Reduce the number of items |
| Data cleaning (remove special characters) | Script | Good — may miss rare characters not in sample |
| Aggregate queries (average, top-N) | Script | Good — scripts handle math accurately |
| Cross-item comparisons | Not supported for large data | Use smaller datasets or split manually |

## Best Practices

1. **Clear Problem Statements**: Write clear, specific queries describing the problem
2. **Use Variable Tags**: Reference input variables using `<variable>` tags in query
3. **Provide Instructions**: Add instruction field to expected outputs for specific requirements
4. **Validate Inputs**: Ensure input variables match the field types specified
5. **Handle Large Inputs**: Break down large inputs if approaching token limit
6. **Check Confidence**: Review confidence score to assess result reliability
7. **Provide Context**: Include relevant context in query for better results
8. **Test with Examples**: Test with sample data before using in production
9. **Handle Errors**: Implement error handling for token limit and LLM failures
10. **Review Explanations**: Check explanation field to understand how result was generated

## Common Use Cases

1. **Data Transformation**: Convert data between formats or units
2. **Information Extraction**: Extract structured data from unstructured text
3. **Image Analysis**: Analyze and describe image content
4. **Calculations**: Perform complex calculations based on multiple inputs
5. **Text Generation**: Generate text based on templates and variables
6. **Data Validation**: Validate data against business rules
7. **Classification**: Classify data into categories
8. **Summarization**: Summarize long text or multiple inputs
9. **Translation**: Translate text between languages
10. **Sentiment Analysis**: Analyze sentiment or tone of text

## Related Catalog Requests

- [Generate Test Data](pages/GenerateTestData.md) - Generate test data for variables
- [Generate Test Samples For Fields](pages/GenerateTestSamplesForFields.md) - Generate test data for multiple fields
- [Generate Step JSON](pages/GenerateStepJSON.md) - Generate conversation steps

## Technical Implementation

### Service Class
- **Class**: `StudioGenerativeAIArea`
- **Method**: `solveAProblem()`
- **Location**: `app.krista.extensions.ai.step_builder.catalog.StudioGenerativeAIArea`

### Key Components
1. **SolveAProblemService**: Main service for problem solving
2. **InputProcessor**: Processes input variables and handles images
3. **SolveAProblemPrompt**: Builds system and user prompts
4. **LLMService**: Handles communication with Text-Centric LLM
5. **ImageProcessor**: Processes File and Camera inputs as base64 images
6. **SolveAProblemScriptProcessor**: Executes LLM-generated JavaScript scripts via GraalVM for large data transformations
7. **TokenCounter**: Model-specific token estimation and safe context limit calculation

### Processing Flow
1. Validate Text-Centric LLM is configured
2. Get LLMService instance
3. Create SolveAProblemService instance with FileRepository
4. Call SolveAProblemService.solve() with parameters
5. Parse Input Variables and Expected Outputs JSON
6. Build input variable map using InputProcessor
   - Process File/Camera fields as base64 images
   - Track ignored files (unsupported formats)
   - Estimate token usage
7. Check token limit (50% of model context window)
   - If exceeded, identify largest part and return error
8. Build system prompt from prompts/solve_a_problem_system.txt
9. Build user prompt from prompts/solve_a_problem_user.txt
   - Include current date/time context (UTC)
   - Include query, input variables, ignored files, expected outputs
   - Include examples from examples/solve_a_problem.txt
10. Send to LLM:
    - If images present: use getAnswerFromImages()
    - Otherwise: use getAnswerFromLLMForSolveAProblem()
11. Convert date fields in response to epoch milliseconds
12. Calculate adjusted confidence score
13. Return formatted JSON response

### LLM Parameters
- **Temperature**: 0.7 (balanced creativity/accuracy)
- **Top K**: 10.0
- **Top P**: 0.95
- **Max Tokens**: 4098

### Supported Image Formats
- PNG (.png)
- JPEG (.jpg, .jpeg)
- GIF (.gif)
- WEBP (.webp)

## Troubleshooting

### Issue: "Input size exceeds the maximum limit" error

**Cause**: Total prompt size exceeds the model's safe context limit (50% of actual context window)

**What happens automatically**: When input contains large list/table variables, the system automatically handles large inputs using one of two strategies:

1. **Script generation**: A representative sample of the data is sent to the LLM, which generates a JavaScript script. The script is then executed on the full dataset locally. This is the fastest and most cost-effective path.
2. **Retry with different data**: If the script fails, the system retries with the same sample plus error context, then with a completely different sample to catch edge cases the first sample missed.

**When you still see this error**: The automatic handling cannot help in these cases:
- **AI judgment tasks**: Tasks requiring AI analysis on each item (sentiment, categorization) cannot be scripted and are not supported for large datasets. Reduce the number of items.
- **Large non-list variables**: A single text/paragraph variable that exceeds the limit (e.g., a 500KB document) cannot be sampled.
- **Large non-list variables alongside lists**: If non-list variables alone exceed the context limit, reducing the list won't help.

**Resolution**:
- The error message identifies which component is largest (Query, Input Variables, or Expected Outputs)
- **If Query is largest**: Simplify the problem statement, remove unnecessary details
- **If Input Variables is largest**: Reduce the number of input variables, shorten text values, or remove large files/images
- **If Expected Outputs is largest**: Reduce the number of expected outputs or simplify instructions
- For image inputs: Reduce image count or use smaller images

### Issue: Low confidence score

**Cause**: LLM uncertain about result or missing expected outputs

**Resolution**:
- Provide more specific query and instructions
- Add more context to input variables
- Simplify expected outputs
- Review explanation field for details
- Verify input data quality and relevance

### Issue: Image not processed

**Cause**: Unsupported file format or file processing error

**Resolution**:
- Check file extension is supported (PNG, JPG, JPEG, GIF, WEBP)
- Verify file is not corrupted
- Check ignored files in explanation field
- Ensure mediaId is valid and file is accessible

### Issue: Missing output variables

**Cause**: LLM unable to generate all expected outputs

**Resolution**:
- Review explanation field for details
- Simplify expected outputs
- Provide more relevant input variables
- Add instructions to expected outputs
- Check if query clearly describes the problem

### Issue: Date fields have unexpected values

**Cause**: Dates are automatically converted to epoch milliseconds

**Resolution**:
- This is expected behavior for Date, Time, DateRange fields
- Convert epoch milliseconds to desired format in your application
- Use appropriate date formatting in subsequent steps

## See Also

- [Generate Test Data](pages/GenerateTestData.md) - Generate test data for variables
- [Generate Test Samples For Fields](pages/GenerateTestSamplesForFields.md) - Generate test data for multiple fields
- [Extension Configuration](pages/ExtensionConfiguration.md) - Configure Text-Centric LLM
- [Home](../README.md) - Extension overview and documentation index

