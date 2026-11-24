# Bi-Directional Step Generation - Knowledge Base

## Overview
This document provides comprehensive knowledge about the bi-directional step generation architecture in StudioAI Extension. It covers the current implementation, architecture, flow, and key components.

---

## Table of Contents
1. [System Architecture](#system-architecture)
2. [Step Types](#step-types)
3. [Two-Phase Generation Process](#two-phase-generation-process)
4. [Key Components](#key-components)
5. [Current Behavior](#current-behavior)
6. [Technical Implementation](#technical-implementation)

---

## System Architecture

### High-Level Flow
```
Studio UI (Authoring Tool)
    ↓
User selects step type + enters query
    ↓
Backend Platform receives request
    ↓
Backend forwards to StudioAI Extension
    ↓
Phase 1: Analysis (Bi-directional Q&A)
    ↓
Phase 2: Step JSON Generation
    ↓
Return generated step to Backend
    ↓
Store in Database
```

### Key Actors
- **Studio**: Authoring tool where authors create conversations/chatbot flows
- **Client**: End users who start conversations
- **Backend**: Receives requests, loads conversations from DB, calls Extension plugin
- **Extension Plugin**: StudioAI codebase - invoked when conversation steps execute

---

## Step Types

### Complete List (8 Steps)
| Step Type | Code | Role | Can Start Conversation? |
|-----------|------|------|------------------------|
| System Trigger | CST_1020 | Event-based trigger | ✅ Yes (Starter Only) |
| Person Makes A Request | CST_1010 | User initiates with input | ✅ Yes (Starter Only) |
| Ask A Person | CST_1040 | Collect input from user | ❌ No |
| Inform A Person | CST_1030 | Display information | ❌ No |
| Ask A System | CST_1050 | Call external system/API | ❌ No |
| Make A Decision | CST_1070 | Conditional routing | ❌ No |
| Loop | CST_1100 | Iterate over collections | ❌ No |
| Manage Information | CST_1130 | Create/update/delete variables | ❌ No |

### Starter Step Rules
- **Only 2 starter steps**: System Trigger OR Person Makes A Request
- **Mutually exclusive**: Cannot use both as starters
- **Cannot be in between**: Must be first step only
- **After starter**: Any combination of remaining 6 steps is possible

---

## Two-Phase Generation Process

### Phase 1: Analysis (Bi-directional Q&A)

**Purpose**: Validate requirements and collect missing information through conversation

**Method**: `analyzeStepGeneration()` in `StepJSONService.java`

**Flow**:
1. User enters query
2. LLM analyzes using analysis prompt (e.g., `ask_a_person_analysis.txt`)
3. LLM responds with one of three statuses:
   - **QUESTION (USER)**: Missing information - ask user
   - **QUESTION (SYSTEM)**: Need system data (entities, requests, etc.)
   - **CONFIRMED**: All information collected - ready for generation

**Multi-turn Conversation**:
- Supports back-and-forth Q&A
- Conversation history maintained across turns
- System questions handled internally (no user interaction)

**System Data Types**:
- `ENTITY_METADATA`: Search for entity by name
- `ENTITY_FULL_DEFINITION`: Get entity field definitions
- `AVAILABLE_REQUESTS`: Search for available API requests

**Analysis Response Structure**:
```json
{
  "status": "CONFIRMED",
  "inlineManageInfo": {
    "needed": true/false,
    "query": "create email field (Email type)",
    "summary": "Create email field (Email type)"
  },
  "mainStep": {
    "stepName": "Ask A Person",
    "query": "ask user for email with message 'enter your email'",
    "summary": "Ask user for email (Email type, required)",
    "estimatedConfig": {
      "message": "enter your email address",
      "variables": [{"name": "email", "dataType": "Email", "isRequired": true}],
      "roles": [],
      "paths": []
    }
  }
}
```

### Phase 2: Step JSON Generation

**Purpose**: Generate final step JSON using validated information from Phase 1

**Method**: `generateStepJSONFromAnalysis()` in `StepJSONService.java`

**Flow**:
1. Receive `AnalysisResponse` from Phase 1
2. Process inline ManageInfo (if needed)
3. Enrich context with new variables
4. Build main step prompt (e.g., `ask_a_person.txt`)
5. Call LLM with main step query
6. Use `StepJSONBuilder` to construct final JSON
7. Return generated step JSON

---

## Key Components

### 1. Analysis Prompt Provider Factory
**File**: `AnalysisPromptProviderFactory.java`

**Supported Steps**:
- Ask A Person → `AskAPersonAnalysisPrompt`
- Inform A Person → `InformAPersonAnalysisPrompt`
- Ask A System → `AskASystemAnalysisPrompt`
- Person Makes A Request → `PersonMakesRequestAnalysisPrompt`
- Make A Decision → `MakeADecisionAnalysisPrompt`
- Loop → `LoopAnalysisPrompt`
- Manage Information → `ManageInfoAnalysisPrompt`
- System Trigger → `SystemTriggerAnalysisPrompt`

### 2. Main Step Prompt Provider
**File**: `PromptProviderFactory.java`

Maps step types to their main generation prompts (Phase 2)

### 3. Step JSON Builder
**File**: `StepJSONBuilderProvider.java`

Constructs final step JSON from LLM response

### 4. Inline ManageInfo Service
**File**: `InlineManageInfoService.java`

**Purpose**: Handle variable creation before main step execution

**Supported Steps**:
- Ask A Person
- Ask A System
- Make A Decision
- Loop

**Process**:
1. Detect if inline ManageInfo needed
2. Process inline query separately
3. Extract created variables
4. Enrich context for main step

---

## Current Behavior

### One Step at a Time
- User must select step type before entering query
- Cannot generate multiple steps from single query
- No automatic step type detection
- Each step requires separate user action

### Manual Step Selection
- User must know which step type to use
- No intelligent step type recommendation
- Requires understanding of all 8 step types

### Context Management
- Context variables passed to each step
- Inline ManageInfo enriches context for main step
- Variables created in one step available to subsequent steps
- Manual tracking of variable availability

---

## Technical Implementation

### Core Service Class
**File**: `studioAI/src/main/java/app/krista/extensions/ai/studio_ai/service/StepJSONService.java`

**Key Methods**:

#### `analyzeStepGeneration()`
```java
public AnalysisResponse analyzeStepGeneration(
    List<AIContextVariable> contextVariables,
    Map<String, Object> optionsSettings,
    List<String> conversationHistory)
```
- Phase 1 entry point
- Handles multi-turn conversation
- Processes SYSTEM questions internally
- Returns AnalysisResponse with status (QUESTION/CONFIRMED)

#### `generateStepJSONFromAnalysis()`
```java
public String generateStepJSONFromAnalysis(
    AnalysisResponse analysisResponse,
    List<AIContextVariable> contextVariables,
    Map<String, Object> optionsSettings)
```
- Phase 2 entry point
- Uses validated analysis from Phase 1
- Processes inline ManageInfo if needed
- Generates final step JSON

#### `enrichContextWithInlineVariables()`
```java
private List<AIContextVariable> enrichContextWithInlineVariables(
    List<AIContextVariable> contextVariables,
    InlineManageInfoService.DetectionResult inlineDetection,
    Map<String, Object> optionsSettings)
```
- Processes inline ManageInfo query
- Extracts newly created variables
- Adds them to context for main step

---

## Prompt Structure

### Analysis Prompts (Phase 1)
**Location**: `studioAI/src/main/resources/prompts/analysis/`

**Files**:
- `ask_a_person_analysis.txt`
- `inform_a_person_analysis.txt`
- `ask_a_system_analysis.txt`
- `person_makes_request_analysis.txt`
- `make_a_decision_analysis.txt`
- `loop_analysis.txt`
- `manage_info_analysis.txt`
- `system_trigger_analysis.txt`

**Key Responsibilities**:
1. Validate query matches step type
2. Auto-generate field names and types when possible
3. Ask questions only when truly necessary
4. Detect inline ManageInfo needs
5. Generate summary for user confirmation
6. Split query into inline + main components

**Response Types**:
- **QUESTION (USER)**: `{"status": "QUESTION", "questionType": "USER", "question": "..."}`
- **QUESTION (SYSTEM)**: `{"status": "QUESTION", "questionType": "SYSTEM", "systemDataNeeded": "ENTITY_METADATA|ENTITY_FULL_DEFINITION|AVAILABLE_REQUESTS", "context": "..."}`
- **CONFIRMED**: `{"status": "CONFIRMED", "inlineManageInfo": {...}, "mainStep": {...}}`

### Main Step Prompts (Phase 2)
**Location**: `studioAI/src/main/resources/prompts/`

**Files**:
- `ask_a_person.txt`
- `inform_a_person.txt`
- `ask_a_system.txt`
- `person_makes_request.txt`
- `make_a_decision.txt`
- `loop.txt`
- `manage_info.txt` / `manage_info_ai_assist.txt`
- `system_trigger.txt`

**Purpose**: Generate actual step JSON configuration

---

## Data Flow Examples

### Example 1: Simple Ask A Person (No Inline)

**User Query**: "ask user for email"

**Phase 1 - Analysis**:
```json
{
  "status": "CONFIRMED",
  "inlineManageInfo": {"needed": false},
  "mainStep": {
    "stepName": "Ask A Person",
    "query": "ask user for email",
    "summary": "Ask user for email (Email type, required)",
    "estimatedConfig": {
      "message": "Please enter your email",
      "variables": [{"name": "email", "dataType": "Email", "isRequired": true}]
    }
  }
}
```

**Phase 2 - Generation**:
- Uses `ask_a_person.txt` prompt
- Generates step JSON with email field configuration
- Returns final JSON to backend

### Example 2: Ask A Person with Inline ManageInfo

**User Query**: "create status field with value 'pending' and ask user for email"

**Phase 1 - Analysis**:
```json
{
  "status": "CONFIRMED",
  "inlineManageInfo": {
    "needed": true,
    "query": "create status field with value 'pending'",
    "summary": "Create status field (Text type) with value 'pending'"
  },
  "mainStep": {
    "stepName": "Ask A Person",
    "query": "ask user for email",
    "summary": "Ask user for email (Email type, required)"
  }
}
```

**Phase 2 - Generation**:
1. Process inline: Create status variable
2. Enrich context with new status variable
3. Generate Ask A Person step with email field
4. Return combined JSON (inline + main step)

---

## Context Variables

### Structure
```java
public class AIContextVariable {
    private String name;           // Variable name (e.g., "email", "customer")
    private String fieldType;      // Data type (e.g., "Email", "Entity", "Text")
    private String value;          // Current value (optional)
    private Map<String, Object> attributes; // Additional properties
}
```

### Usage
- **Phase 1**: Used to validate if variables exist for UPDATE/DELETE operations
- **Phase 2**: Used to reference variables in step configuration
- **Inline Enrichment**: New variables added to context after inline processing

---

## Entity Handling

### Entity Metadata Flow
1. User mentions entity in query (e.g., "Student", "Customer")
2. LLM checks `AVAILABLE_ENTITIES` list
3. If not found → Request `ENTITY_METADATA` (fuzzy search)
4. System returns: `entityId, entityName, catalogId, domainId, ecosystemId, invokers`
5. LLM requests `ENTITY_FULL_DEFINITION` for field details
6. System returns: Full entity with `fieldsProperties` array
7. Entity stored in `optionsSettings` under `workspaceEntitiesMetaData`

---

## Inline ManageInfo Detection

### Detection Logic
**Keywords for Data Operations**:
- CREATE: "create", "set", "assign", "initialize"
- UPDATE: "update", "modify", "change", "set"
- DELETE: "delete", "remove", "clear"
- CALCULATE: "calculate", "compute", "sum", "total"

**When Inline is Needed**:
- Query contains BOTH data operations AND main step action
- Example: "create status and ask user for email" ✅
- Example: "ask user for email" ❌ (no data operation)

### Inline Processing
1. Split query into inline query + main query
2. Process inline query using ManageInfo step logic
3. Extract created/updated variables
4. Add variables to context as `AIContextVariable` objects
5. Main step can now reference these variables

---

## Conversation History Management

### Multi-turn Conversation
**Format**: List of `ConversationMessage` objects
```java
public class ConversationMessage {
    private String role;    // "user" or "assistant"
    private String content; // Message content
}
```

### History Flow
1. User sends initial query → `ConversationMessage.user(query)`
2. LLM responds → `ConversationMessage.assistant(response)`
3. User answers question → `ConversationMessage.user(answer)`
4. LLM responds again → `ConversationMessage.assistant(response)`
5. Continue until CONFIRMED

---

## Error Handling

### Common Error Scenarios
1. **Invalid Step Type**: Throw `IllegalArgumentException`
2. **LLM Returns Null**: Throw `RuntimeException`
3. **Invalid JSON Response**: Throw `RuntimeException` with parse error
4. **Infinite Loop Prevention**: Track last SYSTEM transaction, prevent duplicates
5. **Missing Required Data**: LLM asks QUESTION (USER)

### Infinite Loop Prevention
```java
// Track last SYSTEM call type
String lastTransaction = null; // Format: "SYSTEM:ENTITY_METADATA"

// Block consecutive duplicate SYSTEM calls
if (currentTransaction.equals(lastTransaction)) {
    // Use empty data to break loop
    systemData = "[]";
}
```

---

## References

### Key Files
- **Service**: `StepJSONService.java`
- **Analysis Factory**: `AnalysisPromptProviderFactory.java`
- **Prompt Factory**: `PromptProviderFactory.java`
- **Builder Factory**: `StepJSONBuilderProvider.java`
- **Inline Service**: `InlineManageInfoService.java`
- **Response Handler**: `AnalysisResponseHandler.java`

### Prompt Directories
- **Analysis**: `studioAI/src/main/resources/prompts/analysis/`
- **Main**: `studioAI/src/main/resources/prompts/`
- **Examples**: `studioAI/src/test/resources/prompts/`

---

**Document Version**: 1.0
**Last Updated**: 2026-02-07
**Maintained By**: StudioAI Team

