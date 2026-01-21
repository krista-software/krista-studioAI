# Generate Test Samples For Fields

## Overview

The **Generate Test Samples For Fields** catalog request generates realistic test data samples for multiple fields simultaneously using AI. This request accepts a list of variables with their names and types, and returns a comprehensive JSON object containing sample values for each field.

This is particularly useful when you need to populate test environments with realistic, contextually appropriate data across multiple related fields in a single operation.

## Request Details

| Property | Value |
|----------|-------|
| **Catalog Request Name** | Generate Test Samples For Fields |
| **Area** | Studio Generative AI |
| **Type** | QUERY_SYSTEM |
| **Retry Support** | Yes |

## Input Parameters

| Parameter | Type | Required | Description | Example |
|-----------|------|----------|-------------|---------|
| **Field Variables** | Text (JSON Array) | Yes | Array of variable objects, each containing name and fieldType | `[{"name": "customerName", "fieldType": "Person"}, {"name": "orderDate", "fieldType": "Date"}]` |

### Field Variable Object Structure

Each variable object in the Field Variables array can contain:

| Property | Type | Required | Description | Example |
|----------|------|----------|-------------|---------|
| **name** | String | Yes | Name of the variable | "customerEmail" |
| **fieldType** | String | Yes | Type of the field (see supported types below) | "Email", "Text", "Number", "Date" |
| **metaData** | Object | No | Additional metadata for the field (e.g., options for PickOne) | `{"options": [{"text": "Option1"}, {"text": "Option2"}]}` |
| **subAIContextVariables** | Array | No | Nested variables for complex types (Entity, Table, List, MultiField) | `[{"name": "street", "fieldType": "Street"}]` |

### Supported Field Types

- **Text Types**: Text, Paragraph, ProperNoun, Person, Identifier, RichText, Label
- **Selection Types**: PickOne, PickList/Checkboxes, Switch
- **Numeric Types**: Number, Currency, Percentage
- **Date/Time Types**: Date, Time, DateRange
- **Contact Types**: Email, Phone, URL
- **Address Types**: Street, Street2, City, State, PostalCode, Country
- **Complex Types**: Entity, Table, List, MultiField, Location
- **Other**: File, Image

## Output Parameters

| Parameter | Type | Description | Example |
|-----------|------|-------------|---------|
| **Generated Test Samples** | Text (JSON Object) | JSON object with testSamples containing key-value pairs for each variable | `{"testSamples": {"customerName": "John Doe", "orderDate": 1698768000}}` |

### Output Format

```json
{
  "testSamples": {
    "variable_name_1": value,
    "variable_name_2": value,
    ...
  }
}
```

## Validation Rules

| Rule | Description | Error Type | Error Message |
|------|-------------|------------|---------------|
| **Text-Centric LLM Required** | Text-Centric LLM dependency must be configured | INPUT_ERROR | "Required LLM dependency is missing. Please configure the Text-Centric LLM in the 'Studio AI' extension setup page and verify the connection in the Diagnostics tab" |
| **Field Variables Required** | Field Variables must not be null or empty | SYSTEM_ERROR | "Field Variables is required" |
| **Valid JSON Required** | Field Variables must be valid JSON array | SYSTEM_ERROR | "Error parsing variables: [error details]" |
| **Variable Structure** | Each variable must have name and fieldType | SYSTEM_ERROR | "Invalid variable structure" |

## Error Handling

### INPUT_ERROR
**Cause**: Text-Centric LLM not configured

**Resolution**:
- Navigate to extension setup page
- Configure Text-Centric LLM dependency
- Test connection in diagnostics tab
- Retry test sample generation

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
**Cause**: Invalid JSON, LLM service failure, or unexpected error during generation

**Resolution**:
- Verify Field Variables is valid JSON array
- Check each variable has required name and fieldType properties
- Check LLM service connectivity
- Review extension logs for detailed error information

**Fallback Behavior**: On error, returns empty object `{}`

**Example Error**:
```json
{
  "result": "ERROR",
  "error": {
    "exceptionType": "SYSTEM_ERROR",
    "message": "Error parsing variables: [error details]"
  },
  "outputs": {
    "Generated Date": "[]"
  }
}
```

## Usage Examples

### Example 1: Generate Customer Information

**Input**:
```json
{
  "Field Variables": "[{\"name\": \"customerName\", \"fieldType\": \"Person\"}, {\"name\": \"customerEmail\", \"fieldType\": \"Email\"}, {\"name\": \"customerPhone\", \"fieldType\": \"Phone\"}]"
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Generated Test Samples": "{\"testSamples\": {\"customerName\": \"Sarah Johnson\", \"customerEmail\": \"sarah.johnson@example.com\", \"customerPhone\": \"(555) 123-4567\"}}"
  }
}
```

### Example 2: Generate Order Data with Date and Currency

**Input**:
```json
{
  "Field Variables": "[{\"name\": \"orderNumber\", \"fieldType\": \"Identifier\"}, {\"name\": \"orderDate\", \"fieldType\": \"Date\"}, {\"name\": \"orderTotal\", \"fieldType\": \"Currency\"}]"
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Generated Test Samples": "{\"testSamples\": {\"orderNumber\": \"ORD-123456\", \"orderDate\": 1698768000, \"orderTotal\": 249.99}}"
  }
}
```

### Example 3: Generate Address Information

**Input**:
```json
{
  "Field Variables": "[{\"name\": \"street\", \"fieldType\": \"Street\"}, {\"name\": \"city\", \"fieldType\": \"City\"}, {\"name\": \"state\", \"fieldType\": \"State\"}, {\"name\": \"postalCode\", \"fieldType\": \"PostalCode\"}]"
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Generated Test Samples": "{\"testSamples\": {\"street\": \"123 Main Street\", \"city\": \"Springfield\", \"state\": \"Illinois\", \"postalCode\": \"62701\"}}"
  }
}
```

### Example 4: Generate PickOne Field with Options

**Input**:
```json
{
  "Field Variables": "[{\"name\": \"orderStatus\", \"fieldType\": \"PickOne\", \"metaData\": {\"options\": [{\"text\": \"Pending\"}, {\"text\": \"Processing\"}, {\"text\": \"Shipped\"}, {\"text\": \"Delivered\"}]}}]"
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Generated Test Samples": "{\"testSamples\": {\"orderStatus\": \"Processing\"}}"
  }
}
```

### Example 5: Generate Complex Entity with Nested Fields

**Input**:
```json
{
  "Field Variables": "[{\"name\": \"customerAddress\", \"fieldType\": \"Entity\", \"subAIContextVariables\": [{\"name\": \"street\", \"fieldType\": \"Street\"}, {\"name\": \"city\", \"fieldType\": \"City\"}]}]"
}
```

**Output**:
```json
{
  "result": "SUCCESS",
  "outputs": {
    "Generated Test Samples": "{\"testSamples\": {\"customerAddress\": {\"street\": \"456 Oak Avenue\", \"city\": \"Portland\"}}}"
  }
}
```

## Business Rules

1. **Meaningful Data**: AI generates realistic, believable data appropriate for each field type
2. **Type-Specific Formatting**: Each field type has specific format requirements (see Technical Implementation)
3. **Nested Structures**: Complex types (Entity, Table, List, MultiField) require subAIContextVariables
4. **Null for Missing SubVariables**: If complex type lacks subAIContextVariables, value is null
5. **PickOne/PickList Validation**: Selected values must match defined options text exactly
6. **Percentage Format**: Decimals (0.75) for percentage type, whole numbers (75) otherwise
7. **Date/Time Format**: Unix timestamp format for Date, Time, DateRange, and Location fields
8. **Current Date Context**: Uses current date/time (UTC) for date-related references
9. **Empty on Error**: Returns empty object `{}` if generation fails or response is invalid

## Limitations

- **LLM Dependency**: Quality and format of generated data depend on Text-Centric LLM capabilities
- **Complex Types Require SubVariables**: Entity, Table, List, and MultiField types return null without subAIContextVariables
- **PickOne/PickList Options**: Must provide options in metaData for proper value selection
- **No Cross-Field Validation**: Generated values are independent; no validation of relationships between fields
- **Format Constraints**: Cannot specify custom format patterns beyond field type
- **Single Sample Per Field**: Generates one sample value per field (not multiple samples)

## Best Practices

1. **Provide Complete Variable Definitions**: Include all required properties (name, fieldType)
2. **Use Appropriate Field Types**: Choose field types that best represent your data
3. **Include Options for Selection Fields**: Always provide options metaData for PickOne/PickList
4. **Define SubVariables for Complex Types**: Specify subAIContextVariables for Entity, Table, List, MultiField
5. **Validate Generated Data**: Always validate generated data before using in production
6. **Group Related Fields**: Generate related fields together for better context
7. **Use Descriptive Names**: Clear variable names help AI understand context
8. **Test with Small Sets**: Start with few fields to verify quality before scaling up

## Common Use Cases

1. **Test Environment Setup**: Populate test databases with realistic multi-field data
2. **Form Testing**: Generate complete form data for UI testing
3. **API Testing**: Create realistic request payloads with multiple fields
4. **Demo Preparation**: Generate comprehensive demo datasets
5. **Data Migration Testing**: Create test data for migration scenarios
6. **Integration Testing**: Generate data for testing integrations between systems

## Related Catalog Requests

- [Generate Test Data](pages/GenerateTestData.md) - Generate test data for a single field
- [Generate Status Messages](pages/GenerateStatusMessages.md) - Generate status messages for steps

## Technical Implementation

### Service Class
- **Class**: `StudioGenerativeAIArea`
- **Method**: `generateTestSamplesForFields()`
- **Location**: `app.krista.extensions.ai.step_builder.catalog.StudioGenerativeAIArea`

### Key Components
1. **TestSamplesForFieldsGenerator**: Generates test samples using LLM
2. **TestSamplesForFieldsPrompt**: Builds prompts from variable definitions
3. **AIContextVariable**: DTO for variable definitions
4. **LLMService**: Handles communication with Text-Centric LLM

### Processing Flow
1. Validate Text-Centric LLM is configured
2. Get LLMService instance
3. Create TestSamplesForFieldsGenerator instance
4. Call TestSamplesForFieldsGenerator.generate() with fieldVariables
5. Parse fieldVariables JSON into List<AIContextVariable>
6. Build prompt using TestSamplesForFieldsPrompt.get()
   - Includes current date/time context (UTC)
   - Includes variable definitions with toString()
   - Loads base prompt from prompts/test_samples_for_fields.txt
   - Loads examples from examples/test_samples_for_fields.txt
7. Send prompt to LLM via LLMService.getAnswerFromLLMForSolveAProblem()
   - Uses temperature=1.0, top_k=50.0, top_p=0.90, max_token=2048
   - System prompt: full prompt with examples
   - User prompt: "Provide only the JSON object"
8. Parse LLM response JSON
9. Extract "testSamples" object from response
10. Return complete response as JSON string
11. On error, return empty object "{}"

### LLM Parameters
- **Temperature**: 1.0 (high creativity)
- **Top K**: 50.0
- **Top P**: 0.90
- **Max Tokens**: 2048

## Troubleshooting

### Issue: Empty object returned

**Cause**: LLM failed to generate data or response format was invalid

**Resolution**:
- Check LLM service connectivity
- Verify Field Variables is valid JSON array
- Review extension logs for LLM errors
- Ensure each variable has name and fieldType
- Try with simpler field types first

### Issue: Null values for complex types

**Cause**: Missing subAIContextVariables for Entity, Table, List, or MultiField types

**Resolution**:
- Add subAIContextVariables array to variable definition
- Define nested fields with name and fieldType
- Example: `{"name": "address", "fieldType": "Entity", "subAIContextVariables": [...]}`

### Issue: Invalid PickOne/PickList values

**Cause**: Missing or invalid options in metaData

**Resolution**:
- Add options array to metaData
- Ensure each option has "text" property
- Example: `{"metaData": {"options": [{"text": "Option1"}, {"text": "Option2"}]}}`

### Issue: "Error parsing variables" error

**Cause**: Invalid JSON format in Field Variables

**Resolution**:
- Validate JSON syntax
- Ensure proper escaping of quotes in JSON string
- Use JSON validator to check format
- Verify array structure with square brackets

### Issue: Date fields have unexpected format

**Cause**: Dates are returned as Unix timestamps

**Resolution**:
- This is expected behavior for Date, Time, DateRange, and Location fields
- Convert Unix timestamp to desired format in your application
- Example: 1698768000 represents a specific date/time

## See Also

- [Generate Test Data](pages/GenerateTestData.md) - Generate test data for a single field
- [Generate Status Messages](pages/GenerateStatusMessages.md) - Generate status messages
- [Extension Configuration](pages/ExtensionConfiguration.md) - Configure Text-Centric LLM
- [Home](../README.md) - Extension overview and documentation index

