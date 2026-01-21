# Manage Info Step - User Guide

## Overview

The **Manage Info Step** is a step in Krista Studio that allows you to create, update, and delete variables using natural language. Instead of manually configuring fields and values, you can simply describe what you want to do, and the AI will generate the appropriate configuration.

## What Can You Do?

The Manage Info step supports operations on various field types:

- **Simple Fields**: Text, Number, Date, Boolean, etc.
- **Complex Fields**: Address, DateRange, Location, etc.
- **Lists**: Create and manage lists of any field type
- **MultiFields**: Structured fields with multiple subfields
- **Entities**: Reference and manage entity data from your catalogs

## How to Use

Simply describe your intent in natural language. The AI understands various ways of expressing the same operation.

### Basic Syntax Patterns

**Creating Variables:**
- "Create a text variable named userName"
- "Add a number field called age with value 25"
- "Create a boolean variable isActive set to true"

**Updating Variables:**
- "Update userName to John Doe"
- "Change age to 30"
- "Set isActive to false"

**Deleting Variables:**
- "Delete the userName variable"
- "Remove age"

## Examples

### 1. Simple Field Operations

**Create a text field:**
```
Create a text variable named customerName with value "John Smith"
```

**Update a number field:**
```
Update the age variable to 35
```

**Delete a field:**
```
Delete the customerName variable
```

### 2. Working with Lists

**Create a list with values:**
```
Create a list of text called fruits with values: apple, banana, orange
```

**Add items to an existing list:**
```
Add "mango" and "grape" to the fruits list
```

**Update a list by adding and removing items:**
```
Update fruits list: add "kiwi" at the beginning, remove item at index 2
```

### 3. Working with MultiFields

**Create a MultiField:**
```
Create a MultiField named address with street as text, city as text, and zipCode as number
```

**Create a MultiField with values:**
```
Create a MultiField called person with name "Alice", age 28, and city "New York"
```

**Update MultiField subfields:**
```
Update person: change name to "Bob" and age to 30
```

### 4. Working with Entities

**Create an entity:**
```
Create a Student entity named student1
```

**Create an entity with subfield values:**
```
Create a Student entity named student1 where name is "John" and age is 20
```

**Update entity subfields:**
```
Update student1: set name to "Jane" and age to 21
```

**Delete an entity:**
```
Delete the student1 entity
```

**Delete an entity from the system:**
```
Delete student1 entity from the store completely
```

### 5. Working with Lists of Entities

**Create a list of entities with values:**
```
Create a list of Student entities named studentList with values:
1. name: "Alice", age: 20
2. name: "Bob", age: 22
```

**Update a list of entities:**
```
Update studentList: add a student entity with name "Charlie" and age 23 at the end
```

### 6. Using Context Variables

You can reference existing variables in your expressions:

```
Create a text variable fullName using the value from firstName and lastName variables
```

```
Update age to the value from userAge variable
```

### 7. Complex Nested Structures

**Create nested MultiFields:**
```
Create a MultiField named employee with:
- name as text
- contact as MultiField with email and phone
- address as MultiField with street, city, and zipCode
```

**Create a list of MultiFields:**
```
Create a list of MultiField named orders where each item has:
- orderId as number
- productName as text
- quantity as number
```

## Tips for Best Results

1. **Be Specific**: Clearly state the field name, type, and value
2. **Use Natural Language**: The AI understands various phrasings - use what feels natural
3. **Provide Context**: When updating or deleting, reference the variable name clearly
4. **Entity Operations**: Explicitly mention "entity/entities" when working with entity fields
5. **List Operations**: Specify position (beginning, end, or index) when adding/removing items

## Non-Targeted Areas

The following operations and field types are currently **not supported** by the Manage Info Step:

### Excluded Operations:
- **Share Info**: Sharing information across contexts is not supported
- **Delete Info**: Bulk deletion of information is not supported

### Non-Targeted Field Types:
- **Table**: Table field type is not supported
- **Unknown Entity**: Entities that cannot be identified in the catalog are not supported
- **Selection**: Selection field type is not supported

For these operations and field types, please use manual step configuration in Krista Studio.

## Limitations
- If you want to operate on information related to entity then you must mention "entity/entities" word into the query with the entity name
- When generating complex structures with nested fields, the system reliably supports up to three levels of nesting. Beyond that, behavior isn’t guaranteed and results may vary.

## Need Help?

If the AI doesn't understand your request:
- Try rephrasing in simpler terms
- Break complex operations into smaller steps
- Ensure field names and types are clearly stated
- Check that entity names match those in your catalog
