# Generate Test Data

## Overview

The **Generate Test Data** catalog request generates realistic test data for text variables using AI. This request creates multiple unique sample values based on the field type, field name, and optional context information, making it easy to populate test environments with meaningful data.

This is particularly useful during development and testing when you need realistic sample data that matches the expected format and context of your variables.

## Request Details

| Property | Value |
|----------|-------|
| **Catalog Request Name** | Generate Test Data |
| **Area** | Studio Generative AI |
| **Type** | CHANGE_SYSTEM |
| **Retry Support** | Yes |

## Input Parameters

| Parameter | Type | Required | Description | Example |
|-----------|------|----------|-------------|---------|
| **Field Type** | Text | Yes | Type of the field for which to generate data | "Text", "Email", "Phone", "Number", etc. |
| **Field Name** | Text | Yes | Name of the field (provides context for generation) | "customerEmail", "productName", "orderNumber" |
| **Context** | Text (JSON) | Yes | Additional context information to guide generation | `{"conversationAbout": "E-commerce", "topic": "Orders"}` |
| **Total Count** | Number | Yes | Number of unique samples to generate | 5, 10, 20 |

## Output Parameters

| Parameter | Type | Description | Example |
|-----------|------|-------------|---------|
| **Generated Data** | Text (JSON Array) | Array of generated test data samples | `["john@example.com", "sarah@company.com", "mike@test.org"]` |

## Validation Rules

| Rule | Description | Error Type | Error Message |
|------|-------------|------------|---------------|
| **Text-Centric LLM Required** | Text-Centric LLM dependency must be configured | INPUT_ERROR | "Required LLM dependency is missing. Please configure the Text-Centric LLM in the 'Studio AI' extension setup page and verify the connection in the Diagnostics tab" |
| **Field Type Required** | Field Type must not be null or empty | SYSTEM_ERROR | "Field Type is required" |
| **Field Name Required** | Field Name must not be null or empty | SYSTEM_ERROR | "Field Name is required" |
| **Context Required** | Context must be valid JSON | SYSTEM_ERROR | "Invalid Context format" |
| **Total Count Required** | Total Count must be a positive number | SYSTEM_ERROR | "Total Count must be greater than 0" |

## Error Handling

### INPUT_ERROR
**Cause**: Text-Centric LLM not configured

**Resolution**:
- Navigate to extension setup page
- Configure Text-Centric LLM dependency
- Test connection in diagnostics tab
- Retry test data generation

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
**Cause**: LLM service failure, invalid parameters, or unexpected error during generation

**Resolution**:
- Verify all input parameters are provided and valid
- Check LLM service connectivity
- Review extension logs for detailed error information
- Ensure Context is valid JSON

**Fallback Behavior**: On error, returns empty array `[]`

**Example Error**:
```json
{
  "result": "ERROR",
  "error": {
    "exceptionType": "SYSTEM_ERROR",
    "message": "[detailed error message]"
  },
  "outputs": {
    "Generated Date": "[]"
  }
}
```

## Usage Examples

### Example 1: Generate Email Addresses

**Input**:
```json
{
  "Field Type": "Email",
  "Field Name": "customerEmail",
  "Context": "{\"conversationAbout\": \"Customer Support\", \"topic\": \"Contact Information\"}",
  "Total Count": 5
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Generated Data": "[\"john.doe@example.com\", \"sarah.smith@company.com\", \"mike.johnson@test.org\", \"emily.brown@sample.net\", \"david.wilson@demo.com\"]"
  }
}
```

### Example 2: Generate Product Names

**Input**:
```json
{
  "Field Type": "Text",
  "Field Name": "productName",
  "Context": "{\"conversationAbout\": \"E-commerce\", \"topic\": \"Electronics\"}",
  "Total Count": 3
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Generated Data": "[\"Wireless Bluetooth Headphones\", \"4K Ultra HD Smart TV\", \"Portable Power Bank 20000mAh\"]"
  }
}
```

### Example 3: Generate Phone Numbers

**Input**:
```json
{
  "Field Type": "Phone",
  "Field Name": "contactPhone",
  "Context": "{\"conversationAbout\": \"Customer Registration\", \"region\": \"US\"}",
  "Total Count": 4
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Generated Data": "[\"(555) 123-4567\", \"(555) 234-5678\", \"(555) 345-6789\", \"(555) 456-7890\"]"
  }
}
```

### Example 4: Generate Order Numbers

**Input**:
```json
{
  "Field Type": "Text",
  "Field Name": "orderNumber",
  "Context": "{\"conversationAbout\": \"Order Processing\", \"format\": \"ORD-XXXXXX\"}",
  "Total Count": 5
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Generated Data": "[\"ORD-123456\", \"ORD-234567\", \"ORD-345678\", \"ORD-456789\", \"ORD-567890\"]"
  }
}
```

## Business Rules

1. **Unique Samples**: Generated samples are unique (no duplicates within the result set)
2. **Context-Aware**: AI considers field type, field name, and context to generate appropriate data
3. **Realistic Data**: Generated data is realistic and follows common patterns for the field type
4. **Count Adjustment**: Actual implementation requests `totalCount + 1` samples from LLM to ensure enough unique values
5. **JSON Response**: LLM returns data in JSON format with "samples" key
6. **Empty on Error**: Returns empty array if generation fails or LLM response is invalid
7. **Context Flexibility**: Context can include any key-value pairs to guide generation

## Limitations

- **LLM Dependency**: Quality and format of generated data depend on Text-Centric LLM capabilities
- **No Format Validation**: Generated data is not validated against specific formats (e.g., email regex)
- **Text Types Only**: Primarily designed for text-based field types
- **No Uniqueness Guarantee**: While LLM is instructed to generate unique values, duplicates may occasionally occur
- **Context Parsing**: Context must be valid JSON; invalid JSON will cause errors
- **No Customization**: Cannot specify exact format patterns or constraints beyond context

## Best Practices

1. **Provide Rich Context**: Include relevant context information for better, more specific results
2. **Use Descriptive Field Names**: Clear field names help AI understand what data to generate
3. **Specify Format in Context**: Include format examples or patterns in context for consistent results
4. **Request Appropriate Count**: Request slightly more samples than needed to account for potential duplicates
5. **Validate Generated Data**: Always validate generated data before using in production
6. **Use Consistent Context**: Use similar context structure across related fields for consistency
7. **Test with Small Counts**: Start with small counts (3-5) to verify quality before generating large datasets

## Common Use Cases

1. **Test Environment Setup**: Populate test databases with realistic sample data
2. **Development**: Generate sample data for UI development and testing
3. **Demo Preparation**: Create realistic demo data for presentations
4. **Data Migration Testing**: Generate test data for migration scenarios
5. **Form Testing**: Test form validation with various data samples
6. **API Testing**: Generate test payloads for API testing

## Related Catalog Requests

- [Generate Test Samples For Fields](pages/GenerateTestSamplesForFields.md) - Generate test data for multiple fields simultaneously
- [Generate Status Messages](pages/GenerateStatusMessages.md) - Generate status messages for steps

## Technical Implementation

### Service Class
- **Class**: `StudioGenerativeAIArea`
- **Method**: `generateTestData()`
- **Location**: `app.krista.extensions.ai.step_builder.catalog.StudioGenerativeAIArea`

### Key Components
1. **TestDataGenerator**: Generates test data using LLM
2. **LLMService**: Handles communication with Text-Centric LLM
3. **Prompt Builder**: Constructs prompts from field type, name, and context

### Processing Flow
1. Validate Text-Centric LLM is configured
2. Get LLMService instance
3. Create TestDataGenerator instance
4. Call TestDataGenerator.generate() with parameters
5. TestDataGenerator builds prompt using getPrompt()
   - Increments totalCount by 1 to ensure enough samples
   - Parses context JSON into map
   - Constructs prompt with field type, name, and context
6. Send prompt to LLM via LLMService.getAnswerFromLLM()
7. Parse LLM response JSON
8. Extract "samples" array from response
9. Return samples as JSON array string
10. On error, return empty array "[]"

### Prompt Structure
```
Generate [totalCount+1] unique [fieldType] samples for the field named '[fieldName]'.
The response must be a single JSON object formatted as follows: { "samples": [list of unique strings] }.
Do not include any additional text, explanations, headings, or metadata.
[context key1] = [context value1].
[context key2] = [context value2].
...
```

## Troubleshooting

### Issue: Empty array returned

**Cause**: LLM failed to generate data or response format was invalid

**Resolution**:
- Check LLM service connectivity
- Verify Context is valid JSON
- Review extension logs for LLM errors
- Ensure field type and name are meaningful
- Try with different context or simpler field type

### Issue: Generated data doesn't match expected format

**Cause**: Insufficient context or unclear field type

**Resolution**:
- Provide more specific context with format examples
- Use more descriptive field names
- Include format patterns in context (e.g., "format": "XXX-XXXX")
- Try different field type that better describes the data

### Issue: Duplicate values in generated data

**Cause**: LLM occasionally generates duplicates despite instructions

**Resolution**:
- Request more samples than needed (e.g., request 10 to get 5 unique)
- Filter duplicates in your application code
- Regenerate with different context
- Use more specific field names and context

### Issue: "Required LLM dependency is missing" error

**Cause**: Text-Centric LLM not configured

**Resolution**:
- Navigate to extension setup page
- Configure Text-Centric LLM dependency
- Test connection in diagnostics tab
- Retry test data generation

### Issue: Generated data is too generic

**Cause**: Insufficient context information

**Resolution**:
- Add more context key-value pairs
- Include domain-specific information in context
- Use more descriptive field names
- Provide examples in context

## See Also

- [Generate Test Samples For Fields](pages/GenerateTestSamplesForFields.md) - Generate test data for multiple fields
- [Generate Status Messages](pages/GenerateStatusMessages.md) - Generate status messages
- [Extension Configuration](pages/ExtensionConfiguration.md) - Configure Text-Centric LLM
- [Home](../README.md) - Extension overview and documentation index

