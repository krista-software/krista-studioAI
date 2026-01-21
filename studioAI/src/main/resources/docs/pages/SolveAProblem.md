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
| **Token Limit** | Total prompt size must not exceed 60,000 tokens | INPUT_ERROR | "Input size exceeds the maximum limit (60,000 tokens). The largest component is: [part]. Please reduce the size by simplifying the query, removing unnecessary input variables, or splitting into multiple requests" |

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
    "message": "Input size exceeds the maximum limit (60,000 tokens). The largest component is: Input Variables. Please reduce the size by simplifying the query, removing unnecessary input variables, or splitting into multiple requests"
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

## Business Rules

1. **Variable References**: Use `<variable>variableName</variable>` tags in Query to reference input variables
2. **Image Processing**: File and Camera field types are processed as images (PNG, JPG, JPEG, GIF, WEBP supported)
3. **Unsupported Files**: Non-image files are ignored and listed in ignored files explanation
4. **Date Handling**: Date/Time fields are converted to epoch milliseconds in output
5. **Confidence Score**: Calculated based on LLM confidence and percentage of expected outputs generated
6. **Token Limit**: Total prompt size limited to 60,000 tokens (approximately 45,000 words)
7. **Image Token Estimation**: Images consume tokens based on size (estimated for limit checking)
8. **Empty Query**: Query can be empty string if problem is fully described in expected outputs
9. **MessageTemplate Tags**: `<messageTemplate>` tags are automatically removed from query

## Limitations

- **Token Limit**: Maximum 60,000 tokens for entire prompt (query + inputs + outputs + system prompt)
- **Image Formats**: Only PNG, JPG, JPEG, GIF, WEBP images supported
- **File Size**: Large files may exceed token limits
- **LLM Dependency**: Quality and accuracy depend on Text-Centric LLM capabilities
- **No Real-Time Data**: LLM cannot access real-time information (e.g., current exchange rates, weather)
- **Confidence Score**: Adjusted based on percentage of expected outputs successfully generated
- **Complex Reasoning**: Very complex multi-step reasoning may produce lower confidence scores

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
7. Check token limit (60,000 tokens)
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
- **Max Tokens**: 2048

### Supported Image Formats
- PNG (.png)
- JPEG (.jpg, .jpeg)
- GIF (.gif)
- WEBP (.webp)

## Troubleshooting

### Issue: "Input size exceeds the maximum limit" error

**Cause**: Total prompt size exceeds 60,000 token limit (approximately 45,000 words)

**Resolution**:
- The error message identifies which component is largest (Query, Input Variables, or Expected Outputs)
- **If Query is largest**: Simplify the problem statement, remove unnecessary details
- **If Input Variables is largest**: Reduce the number of input variables, shorten text values, or remove large files/images
- **If Expected Outputs is largest**: Reduce the number of expected outputs or simplify instructions
- Consider splitting the problem into multiple smaller requests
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

