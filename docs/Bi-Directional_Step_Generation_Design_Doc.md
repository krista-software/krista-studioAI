# Bi-Directional Step Generation - Design Document

---

## Problem Statement

**Previous Single-Phase Approach Issues:**

- Direct step generation without validation or user confirmation
- LLM hallucinated missing information and made incorrect assumptions
- No opportunity for users to review before step creation
- Incorrect steps required manual fixes or complete recreation
- Black box operation with no feedback loop
- Users couldn't trust AI-generated steps
- One-way communication model unsuitable for precision authoring

**Impact:**

Poor user experience, wasted time fixing errors, low confidence in AI capabilities.

---

## Solution

**Two-Phase Bi-Directional Process:**

**Phase 1 - Analysis & Validation:**
- Analyze user query against available context (variables, entities, requests)
- Ask clarifying questions if information is missing
- Request system data (entity metadata, request specs) if needed
- Generate human-readable summary of what will be created
- Wait for user confirmation

**Phase 2 - Generation:**
- Execute only after user approval
- Generate actual step configuration using validated information
- Eliminate guesswork and hallucinations
- Ensure complete, verified data before creation

**Key Innovation:**

Bidirectional communication enables the system to ask questions, request data, and confirm understanding before generation. Creates collaborative authoring where AI acts as intelligent assistant, not unpredictable black box.

---

## Architecture Overview

**For PowerPoint (4 Key Points):**

1. **Three-Layer Architecture:** Studio UI (user interface) → Platform (orchestration & data services) → StudioAI Extension (AI processing with KSDK integration)

2. **Two-Phase Processing:** Phase 1 analyzes and validates user queries with specialized prompts for 8 step types; Phase 2 generates validated step configurations using dedicated builder classes

3. **Multi-LLM Support:** Primary and Fallback LLM providers (OpenAI/Claude) configured via invoker attributes with automatic failover for high availability

4. **Bidirectional Communication:** Extension asks user questions via Studio, requests system metadata via KSDK calls to Platform, and confirms with summary before generation

---

**Detailed Architecture:**

**Three Main Layers:**

1. **Studio UI** - Authoring tool where users enter queries
2. **Platform** - Orchestration, routing, and data services
3. **StudioAI Extension** - AI processing (two-phase operation, uses KSDK to call Platform)

**Supported Step Types (8):**
Ask A Person, Ask A System, Inform A Person, Manage Information, Make A Decision, Loop, Person Makes Request, System Trigger

**LLM Service:**
- Multi-provider support (OpenAI, Claude)
- Automatic failover from Primary to Fallback LLM
- Configuration via invoker attributes
- High availability and reliability

**Key Components:**
- Specialized analysis prompts (one per step type)
- Generation prompts with validated data
- Dedicated builder classes for each step type
- Inline ManageInfo support for variable operations

---

## Architecture - Phase 1: Analysis & Validation

**Purpose:** Understand user intent and gather all required information before generation.

**Context Data Injection:**
- Available variables (names, types, scope)
- System requests with complete input parameter specifications
- Entity metadata with full subfield definitions

**LLM Response Types:**

1. **QUESTION (USER)**
   - Missing critical information from user
   - Asks specific clarifying questions
   - Example: "Which customer would you like to retrieve?"

2. **QUESTION (SYSTEM)**
   - Needs additional system data (entity metadata, request specs)
   - Platform fetches data and re-invokes analysis
   - Enriches context with detailed metadata

3. **SUMMARY**
   - All requirements satisfied
   - Human-readable description of what will be created
   - Confirmation checkpoint before generation

---

## Architecture - Phase 2: Step Generation

**Execution:** Only after user confirms Phase 1 summary.

**Process:**
- Takes validated query and context from Phase 1
- Selects appropriate generation prompt for step type
- Calls LLM service to produce structured JSON configuration
- Dedicated builder class validates and constructs ConversationStep object
- Ensures all required fields present, data types correct, relationships valid

**Inline ManageInfo:**
- Creates/manipulates variables BEFORE main step executes
- Generates preProcessingItems for variable operations
- Example: "Calculate total price then ask for confirmation"
  - Inline: Create `totalPrice` variable
  - Main: Ask user "Confirm order with total: {totalPrice}?"

**LLM Service:**
- Abstraction over multiple AI providers (OpenAI, Claude)
- Reads Primary/Fallback LLM config from invoker attributes
- Automatic retry with fallback on primary failure
- High availability across environments

---

## Architecture - Handling User and System Questions

**Decision Logic:** Based on information type and source availability.

**User Questions:**
- Query lacks specificity or has ambiguous references
- Conversational and context-aware
- Guides user to provide exact requirements
- Example: "Update the address" → "Which address field and entity?"

**System Questions:**
- Needs detailed metadata not in initial context
- StudioAI Extension calls Platform via KSDK
- Platform performs fuzzy search for entities/requests
- Platform provides complete metadata (subfields, types, constraints)
- Re-runs analysis with enriched context

**State Management:**
- Accumulates responses across question-answer cycles
- Builds complete picture of requirements
- Iterative refinement until sufficient information
- Transitions from questioning to confirmation

---

## Architecture - Context Data Flow

**Data Source:** Platform → StudioAI Extension via optionsSettings

**Three Critical Data Sets:**

1. **Context Variables**
   - Names, types, current scope
   - Distinguishes simple (Text, Number), complex (Entity, MultiField), collection (List) types

2. **Available Requests** (Enhanced)
   - Request names with extension info
   - Complete input parameter specifications (name, type)
   - Eliminates parameter guessing and hallucination
   - Empty array = no parameters needed

3. **Entity Metadata**
   - Complete entity structure with all subfields
   - Exact subfield names and types
   - Platform handles fuzzy search
   - Extension uses precise metadata for accuracy

**Processing:** AnalysisPromptProviderFactory formats and injects into LLM prompt

---

## End-to-End Flow

**For PowerPoint - What We're Doing (5 Key Points):**

1. **Understanding User Intent:** When a user types a natural language request like "ask the user for their email address," the StudioAI Extension analyzes the query to understand what conversation step needs to be created. It checks available context including existing variables, system requests, and entity definitions to validate the request.

2. **Asking for Missing Information:** If the extension needs more details, it asks questions back to the user through Studio. For example, if the user says "retrieve customer data" without specifying which customer, it asks "Which customer would you like to retrieve?" This back-and-forth conversation ensures nothing is assumed or hallucinated.

3. **Fetching System Metadata When Needed:** When the extension needs technical details about entities or system requests that aren't in the initial context, it calls the Platform via KSDK to fetch complete metadata. This ensures the LLM has accurate information about field names, data types, and required parameters.

4. **Confirming Before Creating:** Once all information is gathered, the extension generates a plain-English summary describing exactly what will be created, such as "I will create an Ask A Person step that collects the user's email and stores it in the 'userEmail' variable." The user reviews this summary in Studio and approves before anything is generated.

5. **Generating the Validated Step:** Only after user approval does the extension generate the actual step configuration. It uses the LLM to create structured JSON, validates it through step builders, processes any inline variable operations, and returns the complete step to Platform for creation in Studio. This ensures every generated step is accurate and matches user expectations.

---

**Detailed Step-by-Step Process:**

1. **User Input:** Enter natural language query in Studio with step type selection
2. **Routing:** Platform routes to StudioAI Extension with optionsSettings (context variables, requests, entities)
3. **Phase 1 Start:** Select analysis prompt for step type
4. **Context Enrichment:** AnalysisPromptProviderFactory formats and injects context data
5. **LLM Call:** Primary LLM processes prompt (fallback on failure)
6. **Response Handling:**
   - **QUESTION (USER):** Send question to Studio → Studio displays to user → User answers → Studio sends answer back → Restart with new context
   - **QUESTION (SYSTEM):** StudioAI Extension calls Platform via KSDK → Platform fetches metadata → Re-invoke with enriched context
   - **SUMMARY:** Send summary to Studio → Studio displays confirmation → User approves in Studio
7. **Phase 2 Start:** User approves in Studio → Platform invokes generation request
8. **Step Generation:** LLM produces structured JSON configuration
9. **Validation:** Step builder validates and constructs ConversationStep object
10. **Inline Processing:** Process preProcessingItems if inline ManageInfo present
11. **Completion:** Return ConversationStep JSON → Platform creates step in Studio

---

## New Catalog Request Enhancement

**Previous Problem:**
- LLM only had request names, no parameter information
- Frequent errors: asking for non-existent parameters or missing required ones
- Guesswork led to incorrect step configurations
- Users frustrated with incorrect Ask A System steps

**New Approach - Input Parameters in Available Requests:**

Platform now provides complete input parameter specifications in the available requests list sent to StudioAI Extension:

```json
{
  "name": "Get Customer Details",
  "extensionName": "CRM",
  "inputParameters": [
    {"name": "Customer ID", "type": "Text"},
    {"name": "Include Orders", "type": "Boolean"}
  ]
}
```

**How It Works:**

1. Platform sends available requests with inputParameters array to Extension
2. Extension injects this into analysis prompt
3. LLM sees exact parameter names and types for each request
4. LLM asks user for parameter VALUES only (not parameter definitions)
5. If inputParameters is empty array [], LLM knows no values needed
6. Bidirectional flow ensures all required values collected before generation

**Benefits:**
- Eliminates LLM hallucination of non-existent parameters
- Prevents missing required parameters
- LLM asks specifically for values: "What is the Customer ID?"
- Dramatically improves Ask A System step accuracy
- Reduces user frustration and manual corrections
- Works seamlessly with Phase 1 validation

**Example Scenario:**

User query: "Call the customer API"

**Old Behavior:**
- LLM guesses parameters, might ask for "customer_id", "customerId", or "id"
- Might miss required parameters entirely
- Generated step often incorrect

**New Behavior:**
- LLM sees inputParameters: [{"name": "Customer ID", "type": "Text"}]
- LLM asks: "What Customer ID should I use?"
- User provides value or variable reference
- Generated step is accurate

---

## API Specification

### Extension Request API

**Request Name:** "Generate Step JSON"

**Invoked By:** Platform (when user creates step in Studio)

**Input Parameters:**

```json
{
  "query": "User's natural language query",
  "stepType": "ASK_A_PERSON | ASK_A_SYSTEM | INFORM_A_PERSON | MANAGE_INFO | MAKE_A_DECISION | LOOP | PERSON_MAKES_REQUEST | SYSTEM_TRIGGER",
  "phase": "ANALYSIS | GENERATION",
  "optionsSettings": {
    "contextVariables": [...],
    "availableRequests": [...],
    "entityMetadata": [...],
    "previousResponse": {...}
  }
}
```

**optionsSettings Details:**

1. **contextVariables** - Array of variables available in conversation
   ```json
   [
     {"name": "customerName", "type": "Text", "scope": "current"},
     {"name": "orderList", "type": "List", "scope": "current"}
   ]
   ```

2. **availableRequests** - Array of system requests with input parameters
   ```json
   [
     {
       "name": "Get Customer Details",
       "extensionName": "CRM",
       "inputParameters": [
         {"name": "Customer ID", "type": "Text"}
       ]
     }
   ]
   ```

3. **entityMetadata** - Array of entities with subfield definitions
   ```json
   [
     {
       "entityName": "Customer",
       "subfields": [
         {"name": "customerId", "type": "Text"},
         {"name": "email", "type": "Text"}
       ]
     }
   ]
   ```

### Phase 1 Response (Analysis)

Response sent to Platform, which forwards to Studio. Structure:

```json
{
  "responseType": "QUESTION_USER | QUESTION_SYSTEM | SUMMARY",
  "message": "Question or summary text",
  "dataRequest": {
    "type": "ENTITY_METADATA | REQUEST_METADATA",
    "entityName": "Customer",
    "requestName": "Get Customer Details"
  },
  "validatedQuery": "Processed query with extracted information"
}
```

**Response Types:**

1. **QUESTION (USER)**
   ```json
   {
     "responseType": "QUESTION_USER",
     "message": "Which customer would you like to retrieve?",
     "validatedQuery": "Retrieve customer data"
   }
   ```
   - Platform forwards message to Studio
   - Studio displays question to user
   - User answer sent back through Platform
   - Re-invokes analysis with answer in context

2. **QUESTION (SYSTEM)**
   ```json
   {
     "responseType": "QUESTION_SYSTEM",
     "dataRequest": {
       "type": "ENTITY_METADATA",
       "entityName": "Customer"
     }
   }
   ```
   - StudioAI Extension calls Platform via KSDK
   - Platform performs fuzzy search and fetches metadata
   - Platform returns metadata to Extension
   - Re-invokes analysis with enriched context

3. **SUMMARY**
   ```json
   {
     "responseType": "SUMMARY",
     "message": "I will create an Ask A Person step that asks for customer name and stores it in the 'customerName' variable. Proceed?",
     "validatedQuery": "Ask user for customer name"
   }
   ```
   - Sent to Studio for user confirmation
   - User approves/rejects in Studio
   - If approved, Platform invokes Phase 2

### Phase 2 Response (Generation)

Complete ConversationStep JSON structure:

```json
{
  "stepType": "ASK_A_PERSON",
  "configuration": {
    "message": "What is the customer name?",
    "infoItems": [
      {
        "variableName": "customerName",
        "fieldType": "Text",
        "label": "Customer Name"
      }
    ]
  },
  "preProcessingItems": [
    {
      "operationType": "AI_ASSIST",
      "problemStatement": "Calculate total price",
      "outputVariables": ["totalPrice"]
    }
  ]
}
```

**Structure:**
- `stepType` - One of 8 supported step types
- `configuration` - Step-specific configuration (varies by type)
- `preProcessingItems` - Optional inline ManageInfo operations
- Follows platform's ConversationStep schema
- Platform validates and creates step in Studio

### KSDK Calls (Extension to Platform)

**Used For:** Fetching system metadata during Phase 1

**Example - Fetch Entity Metadata:**

```java
// StudioAI Extension calls Platform via KSDK
EntityMetadata metadata = ksdkClient.getEntityMetadata(entityName);
```

**Example - Fetch Request Metadata:**

```java
// StudioAI Extension calls Platform via KSDK
RequestMetadata metadata = ksdkClient.getRequestMetadata(requestName);
```

**Returns:** Complete metadata with subfields, types, constraints

### LLM Configuration

**Source:** Invoker Attributes (configured in Platform)

**Required Attributes:**
- `Primary LLM` - "OpenAI" or "Claude"
- `Primary LLM API Key` - API key for primary provider

**Optional Attributes:**
- `Fallback LLM` - "OpenAI" or "Claude"
- `Fallback LLM API Key` - API key for fallback provider

**Security:**
- API keys stored securely in Platform
- Never exposed to users
- Never logged in error messages
- Different workspaces can use different providers

---

## Limitations

**1. File and Camera Field Restrictions**
- Cannot assign default/constant values to File or Camera fields
- File upload not supported in extension context
- Can create field definition but not populate with file data
- Users must manually upload files after step creation
- Analysis phase warns users when detected

**2. Entity Subfield Name Precision**
- LLM must use exact subfield names from entity metadata
- No variations, abbreviations, or close matches allowed
- Platform handles fuzzy search for entity identification
- Extension uses precise metadata for accuracy
- Ensures data integrity but requires exact technical field names

**3. Inline ManageInfo Scope**
- Limited to AI_ASSIST operation type only
- Uses LLM-powered calculations and transformations
- Executes before main step (cannot reference main step outputs)
- Dependency ordering constraint for variable creation

**4. LLM Token Limits**
- Subject to provider token limits
- Large context data (many variables/entities/requests) may exceed limits
- No automatic context truncation or summarization
- Rarely impacts normal usage
- May affect very large, complex conversation flows

**5. Multi-Turn Context Memory**
- Each analysis-generation cycle is independent
- Accumulates context within single cycle only
- No memory across separate step generation requests
- Cannot reference previous session information unless in current context variables

---

**Document Version:** 1.0
**Last Updated:** January 2026
**Status:** Active Development


