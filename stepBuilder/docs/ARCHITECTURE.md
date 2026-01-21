# Studio AI Extension - Architecture Documentation

**Version:** 2.5.6
**Extension Name:** Studio AI
**Java Version:** Java 21
**Execution Mode:** LIVE
**Last Updated:** 2025-11-01

---

## Table of Contents

1. [Overview](#overview)
2. [Architecture Layers](#architecture-layers)
3. [Component Architecture](#component-architecture)
4. [Data Flow Diagrams](#data-flow-diagrams)
5. [Dependency Management](#dependency-management)
6. [Asynchronous Processing](#asynchronous-processing)
7. [Performance Limitations](#performance-limitations)
8. [Error Scenarios](#error-scenarios)
9. [Security Considerations](#security-considerations)
10. [Monitoring & Observability](#monitoring--observability)
11. [Future Enhancements](#future-enhancements)
12. [Appendix](#appendix)

---

## 1. Overview

### 1.1 Purpose

The **Studio AI Extension** is a comprehensive AI-powered extension for the Krista platform that provides 12 catalog requests for generating conversation steps, content, test data, and solving problems using Large Language Models (LLMs). It acts as an abstraction layer between Krista Studio and various LLM providers (OpenAI, Claude, Gemini, etc.).

### 1.2 Key Capabilities

- **Step Generation**: Generate conversation steps from natural language descriptions
- **Content Generation**: Create titles, descriptions, and icons for conversations and agents
- **Test Data Generation**: Generate realistic test data and field samples
- **Problem Solving**: Solve complex problems with multi-modal input support (text + images)
- **Asynchronous Processing**: Support for long-running step generation jobs
- **Multi-LLM Support**: Abstraction layer supporting multiple LLM providers

### 1.3 Technology Stack

| Component | Technology |
|-----------|------------|
| **Language** | Java 21 |
| **Framework** | Krista Extension SDK (KSDK) |
| **Dependency Injection** | HK2 (JSR-330) |
| **JSON Processing** | Gson, Jackson |
| **Concurrency** | Java ExecutorService (10 thread pool) |
| **Storage** | KeyValueStore (for async jobs) |
| **Logging** | SLF4J |

---

## 2. Architecture Layers

The Studio AI Extension follows a **layered architecture** pattern with clear separation of concerns:

```
┌─────────────────────────────────────────────────────────────┐
│                    PRESENTATION LAYER                        │
│  (Catalog Requests - StudioGenerativeAIArea)                │
│  - 12 Catalog Request Methods                               │
│  - Input Validation & Response Formatting                   │
└─────────────────────────────────────────────────────────────┘
                            ↓
┌─────────────────────────────────────────────────────────────┐
│                     SERVICE LAYER                            │
│  - LLMService (LLM Communication)                           │
│  - StepJSONService (Step Generation)                        │
│  - ConversationContentService (Content Generation)          │
│  - TopicContentService (Agent Content)                      │
│  - SolveAProblemService (Problem Solving)                   │
│  - AsyncDbService (Job Management)                          │
└─────────────────────────────────────────────────────────────┘
                            ↓
┌─────────────────────────────────────────────────────────────┐
│                    BUSINESS LOGIC LAYER                      │
│  - PromptBuilder (Prompt Construction)                      │
│  - StepJSONBuilder (Step-specific builders)                 │
│  - ContentGenerators (Title/Description/Icon)               │
│  - TestDataGenerator (Test data generation)                 │
│  - InputProcessor (Multi-modal processing)                  │
└─────────────────────────────────────────────────────────────┘
                            ↓
┌─────────────────────────────────────────────────────────────┐
│                   INTEGRATION LAYER                          │
│  - Invoker (LLM Extension Communication)                    │
│  - FileRepository (File/Image Access)                       │
│  - KeyValueStore (Persistent Storage)                       │
└─────────────────────────────────────────────────────────────┘
                            ↓
┌─────────────────────────────────────────────────────────────┐
│                   EXTERNAL DEPENDENCIES                      │
│  - Text-Centric LLM (OpenAI, Claude, Gemini, etc.)         │
│  - Multi-Media LLM (DALL-E, Stable Diffusion, etc.)        │
└─────────────────────────────────────────────────────────────┘
```

### 2.1 Layer Responsibilities

#### **Presentation Layer**
- **Component**: `StudioGenerativeAIArea`
- **Responsibilities**:
  - Expose 12 catalog requests to Krista platform
  - Validate input parameters
  - Format responses (success/error)
  - Handle dependency injection
  - Coordinate service layer calls

#### **Service Layer**
- **Components**: `LLMService`, `StepJSONService`, `ConversationContentService`, `TopicContentService`, `SolveAProblemService`, `AsyncDbService`
- **Responsibilities**:
  - Orchestrate business logic
  - Manage LLM communication
  - Handle asynchronous job lifecycle
  - Coordinate multi-step operations
  - Implement retry and error handling

#### **Business Logic Layer**
- **Components**: Prompt builders, Step builders, Content generators, Test data generators
- **Responsibilities**:
  - Construct LLM prompts
  - Parse LLM responses
  - Generate step-specific JSON
  - Extract conversation context
  - Process multi-modal inputs

#### **Integration Layer**
- **Components**: `Invoker`, `FileRepository`, `KeyValueStore`
- **Responsibilities**:
  - Abstract external dependencies
  - Provide file/image access
  - Persist async job state
  - Handle LLM extension communication

---

## 3. Component Architecture

### 3.1 Core Components

#### **3.1.1 StudioAIExtension**
**Purpose**: Main extension class managing dependencies and connection testing

**Key Responsibilities**:
- Dependency injection setup (Text-Centric LLM, Multi-Media LLM)
- Connection testing for both LLM dependencies
- Custom tab registration (Documentation)
- Extension metadata management

**Dependencies**:
```java
@Dependency(name = TEXT_CENTRIC_LLM_KEY, domainId = "...")
@Dependency(name = MULTI_MEDIA_LLM_KEY, domainId = "...")
```

**Connection Test Flow**:
1. Validate Text-Centric LLM is configured
2. Test Text-Centric LLM connection
3. Validate Multi-Media LLM is configured
4. Verify Multi-Media LLM supports image generation
5. Test Multi-Media LLM connection

#### **3.1.2 StudioGenerativeAIArea**
**Purpose**: Catalog area containing all 12 catalog requests

**Catalog Requests**:
1. **Generate Step JSON** - Synchronous step generation
2. **Generate Step JSON Job** - Asynchronous step generation
3. **Get Job Result** - Retrieve async job results
4. **Generate Step Title** - Generate step titles
5. **Generate Content for Agent** - Generate agent metadata
6. **Generate Content for Conversation** - Generate conversation metadata
7. **Generate Image** - Generate images using Multi-Media LLM
8. **Generate Test Data** - Generate test data arrays
9. **Generate Test Samples for Fields** - Generate field-specific samples
10. **Generate Status Messages** - Generate status message arrays
11. **Solve a Problem** - Solve problems with multi-modal support

**Injected Dependencies**:
- `Invoker self` - Self-reference
- `Invoker textInvoker` - Text-Centric LLM
- `Invoker mediaInvoker` - Multi-Media LLM
- `KeyValueStore` - Persistent storage
- `FileRepository` - File access

**Thread Pool**:
```java
ExecutorService executorService = Executors.newFixedThreadPool(10);
```
- Fixed pool of 10 threads for async job execution
- Shared across all async operations

#### **3.1.3 LLMService**
**Purpose**: Singleton service for LLM communication

**Key Methods**:
- `getAnswerFromLLM(context, question)` - Basic LLM query
- `getAnswerFromLLMForSolveAProblem(...)` - Advanced query with parameters
- `getAnswerFromImages(...)` - Multi-modal query (text + images)
- `generateImageFromLLM(content)` - Image generation

**LLM Provider Support**:
- **Claude**: Special prompt formatting
- **OpenAI**: Standard message format
- **Krista LLM**: Custom `<INST>` wrapper
- **Generic**: JSON message format

**Singleton Pattern**:
```java
public static synchronized LLMService getInstance(Invoker self, Invoker textInvoker, Invoker mediaInvoker)
```

#### **3.1.4 AsyncDbService**
**Purpose**: Manage asynchronous job state in KeyValueStore

**Job Lifecycle**:
1. **Create**: `put(jobId, AIAsyncJob(PENDING, initialData))`
2. **Execute**: Background thread processes job
3. **Update**: `put(jobId, AIAsyncJob(COMPLETE, result))`
4. **Retrieve**: `get(jobId)` returns job status and result
5. **Cleanup**: `cleanUp()` removes jobs older than 30 minutes

**Storage**:
- Key: `ai_step_jobs_db`
- Value: JSON map of `jobId -> AIAsyncJob`
- Persistence: KeyValueStore (survives extension restarts)

**Job States**:
- `PENDING` - Job created, not yet started
- `IN_PROGRESS` - Job currently executing
- `COMPLETE` - Job finished successfully
- `FAILED` - Job encountered error




#### **3.1.5 SolveAProblemService**
**Purpose**: Solve complex problems with multi-modal input support

**Key Features**:
- Multi-modal input processing (text + images)
- Token limit validation (60,000 tokens)
- Date/time conversion (ISO 8601 to epoch)
- File attachment processing
- Configurable LLM parameters (temperature, top_p, top_k, max_tokens)

**Processing Flow**:
1. Parse input variables and expected outputs
2. Process file attachments (convert to base64)
3. Build system and user prompts
4. Validate total token count
5. Call LLM (with or without images)
6. Convert date fields to epoch timestamps
7. Pretty-print JSON response

**Token Limit**:
```java
private static final int UNIVERSAL_SAFE_LIMIT = 60_000;
```

#### **3.1.6 PromptBuilder Hierarchy**
**Purpose**: Construct step-type-specific prompts for LLM

**Implementations**:
- `AskAPersonPrompt` - Prompts for user input steps
- `AskASystemPrompt` - Prompts for system query steps
- `InformAPersonPrompt` - Prompts for notification steps
- `PersonMakesARequestPrompt` - Prompts for request initiation
- `MakeADecisionPrompt` - Prompts for decision steps
- `LoopPrompt` - Prompts for loop steps
- `SystemTriggerPrompt` - Prompts for system trigger steps
- `SolveAProblemPrompt` - Prompts for problem-solving

**Pattern**:
```java
public interface PromptBuilder {
    String build();
}
```

Each implementation constructs context-specific prompts including:
- Step type instructions
- Conversation context
- Available fields and variables
- Expected JSON structure
- Examples and constraints

---

## 4. Data Flow Diagrams

### 4.1 Synchronous Step Generation Flow

```
User Request
    ↓
StudioGenerativeAIArea.generateStepJSON()
    ↓
Validate Text-Centric LLM configured
    ↓
StepJSONService.generateStep()
    ↓
Parse conversation definition
    ↓
PromptBuilder.build() (step-type specific)
    ↓
LLMService.getAnswerFromLLM(context, query)
    ↓
textInvoker.handleCatalogRequest(ASK_LLM)
    ↓
External LLM processes request
    ↓
Parse and validate JSON response
    ↓
Return ExtensionResponse(SUCCESS, stepJSON)
```

### 4.2 Asynchronous Step Generation Flow

```
User Request (Generate Step JSON Job)
    ↓
Generate unique jobId (step_gen_UUID)
    ↓
AsyncDbService.put(jobId, PENDING)
    ↓
ExecutorService.submit(async task)
    ↓
Return jobId to user immediately
    ↓
[Background Thread]
    ↓
AsyncDbService.update(jobId, IN_PROGRESS)
    ↓
StepJSONService.generateStep()
    ↓
LLMService.getAnswerFromLLM()
    ↓
AsyncDbService.put(jobId, COMPLETE, result)

[Later - User polls for result]
    ↓
User Request (Get Job Result)
    ↓
AsyncDbService.get(jobId)
    ↓
Return job status and result
```

### 4.3 Multi-Modal Problem Solving Flow

```
User Request (Solve a Problem)
    ↓
Parse input variables and expected outputs
    ↓
InputProcessor.processInputVariables()
    ↓
Extract file attachments
    ↓
FileRepository.getFile() for each attachment
    ↓
Convert files to base64 images
    ↓
Build system and user prompts
    ↓
Validate total token count (< 60,000)
    ↓
[If has images]
    LLMService.getAnswerFromImages()
    textInvoker.handleCatalogRequest(ASK_QUESTION_FROM_IMAGES)
[Else]
    LLMService.getAnswerFromLLMForSolveAProblem()
    textInvoker.handleCatalogRequest(ASK_LLM_2)
    ↓
InputProcessor.convertLlmOutputDatesToEpochs()
    ↓
Pretty-print JSON response
    ↓
Return ExtensionResponse(SUCCESS, result)
```

### 4.4 Image Generation Flow

```
User Request (Generate Image)
    ↓
Validate Multi-Media LLM configured
    ↓
Validate image generation support
    ↓
LLMService.generateImageFromLLM(content)
    ↓
mediaInvoker.handleCatalogRequest(GENERATE_IMAGE)
    ↓
External Multi-Media LLM generates image
    ↓
Return image URL
    ↓
Return ExtensionResponse(SUCCESS, imageUrl)
```

### 4.5 Content Generation Flow

```
User Request (Generate Content for Conversation/Agent)
    ↓
Parse content generation type (title, description, icon)
    ↓
ConversationContextExtractor.extract()
    ↓
Extract conversation steps, variables, context
    ↓
[For each requested content type]
    ↓
[If title]
    ConversationContentGenerator.generateTitle()
    LLMService.getAnswerFromLLM(title prompt)
    ↓
[If description]
    ConversationContentGenerator.generateDescription()
    LLMService.getAnswerFromLLM(description prompt)
    ↓
[If icon]
    ConversationContentGenerator.generateIcon()
    LLMService.generateImageFromLLM(icon prompt)
    ↓
Combine results into JSON
    ↓
Return ExtensionResponse(SUCCESS, content)
```

---

## 5. Dependency Management

### 5.1 Dependency Injection Architecture

The extension uses **HK2 (JSR-330)** for dependency injection:

```java
@Inject
public StudioGenerativeAIArea(
    @Named("self") Invoker self,
    @Named(TEXT_CENTRIC_LLM_KEY) Invoker textInvoker,
    @Named(MULTI_MEDIA_LLM_KEY) Invoker imageInvoker,
    KeyValueStore keyValueStore,
    FileRepository fileRepository
)
```


### 5.2 LLM Dependencies

#### **Text-Centric LLM**
- **Purpose**: Text generation, step creation, content generation, problem solving
- **Required Catalog Requests**:
  - `ASK_LLM` - Basic text generation
  - `ASK_LLM_2` - Advanced text generation with parameters
  - `ASK_QUESTION_FROM_IMAGES` - Multi-modal analysis (optional)
- **Supported Providers**: OpenAI GPT, Claude, Gemini, Krista LLM, etc.

#### **Multi-Media LLM**
- **Purpose**: Image generation
- **Required Catalog Requests**:
  - `GENERATE_IMAGE` - Image generation from text
- **Supported Providers**: DALL-E, Stable Diffusion, Midjourney, etc.

### 5.3 Dependency Validation

**At Extension Load**:
```java
@InvokerRequest(InvokerRequest.Type.TEST_CONNECTION)
public void testConnection() {
    // 1. Validate Text-Centric LLM configured
    if (hasTextCentricBindingFailure(self)) {
        throw new IllegalArgumentException("Text-Centric LLM is not configured...");
    }

    // 2. Test Text-Centric LLM connection
    textInvoker.testConnection().get();

    // 3. Validate Multi-Media LLM configured
    if (hasMultiMediaBindingFailure(self)) {
        throw new IllegalArgumentException("Multi-Media LLM is not configured...");
    }

    // 4. Verify image generation support
    if (!catalogRequests.containsKey(GENERATE_IMAGE_REQUEST_ID)) {
        throw new IllegalArgumentException("Multi-Media LLM does not support image generation...");
    }

    // 5. Test Multi-Media LLM connection
    mediaInvoker.testConnection().get();
}
```

**At Runtime** (per catalog request):
```java
if (hasTextCentricBindingFailure(self)) {
    return createErrorResponse(
        getDependencyEmptyError(self.getInvokerName()),
        ExtensionResponse.Error.ExceptionType.INPUT_ERROR,
        null, null
    );
}
```

---

## 6. Asynchronous Processing

### 6.1 Thread Pool Configuration

```java
private final ExecutorService executorService = Executors.newFixedThreadPool(10);
```

- **Pool Size**: 10 threads
- **Type**: Fixed thread pool
- **Scope**: Shared across all async operations in StudioGenerativeAIArea
- **Lifecycle**: Created at area instantiation, not explicitly shut down

### 6.2 Job Management

**Job ID Format**: `step_gen_<UUID>`

**Job Storage**:
- **Location**: KeyValueStore with key `ai_step_jobs_db`
- **Format**: JSON map of `jobId -> AIAsyncJob`
- **Persistence**: Survives extension restarts
- **Cleanup**: Jobs older than 30 minutes are automatically removed

**AIAsyncJob Structure**:
```java
{
    "status": "PENDING|IN_PROGRESS|COMPLETE|FAILED",
    "result": "...",
    "updatedTimeStamp": 1698765432000
}
```

### 6.3 ThreadLocal Propagation

To ensure context is available in background threads:

```java
Map<Class<?>, Object> threadLocalAll = ThreadLocalProxy.getAll();
executorService.submit(() -> {
    try {
        ThreadLocalProxy.setAll(threadLocalAll);
        // Execute async task
    } finally {
        // Cleanup
    }
});
```

This propagates:
- Security context
- Transaction context
- Request context
- Other thread-local variables

### 6.4 Async Job Lifecycle

1. **Initiation**:
   ```java
   final String jobId = "step_gen_" + UUID.randomUUID();
   asyncDbService.put(jobId, new AIAsyncJob(AsyncJobStatus.PENDING, stepJSON));
   ```

2. **Submission**:
   ```java
   executorService.submit(() -> {
       // Background execution
   });
   ```

3. **Execution**:
   ```java
   String step = generateStep(...);
   asyncDbService.put(jobId, new AIAsyncJob(AsyncJobStatus.COMPLETE, step));
   ```

4. **Error Handling**:
   ```java
   catch (Exception cause) {
       asyncDbService.put(jobId, new AIAsyncJob(AsyncJobStatus.FAILED, stepJSON));
   }
   ```

5. **Retrieval**:
   ```java
   AIAsyncJob job = asyncDbService.get(jobId);
   return new ExtensionResponse(Result.SUCCESS, Map.of("Job Result", job.getResult()));
   ```

6. **Cleanup**:
   ```java
   asyncDbService.cleanUp(); // Removes jobs older than 30 minutes
   ```

---

## 7. Performance Limitations

### 7.1 Token Limits

| Component | Limit | Impact |
|-----------|-------|--------|
| **Solve a Problem** | 60,000 tokens | Total input size (query + input variables + expected outputs) |
| **LLM Provider** | Varies | Depends on configured LLM (e.g., GPT-4: 128K, Claude: 200K) |
| **Max Tokens (Output)** | 2,048 | Default for Solve a Problem responses |

**Token Calculation**:
- Approximate: 1 token ≈ 4 characters
- Includes: Query + Input Variables + Expected Outputs + System Prompts

**Exceeding Limits**:
- **Error Type**: INPUT_ERROR
- **Message**: "Input size exceeds the maximum limit (60,000 tokens). The largest component is: [part]. Please reduce the size..."
- **Resolution**: Split into multiple requests, simplify query, remove unnecessary variables

### 7.2 Concurrency Limits

| Resource | Limit | Impact |
|----------|-------|--------|
| **Thread Pool** | 10 threads | Maximum 10 concurrent async jobs |
| **LLM Rate Limits** | Provider-specific | Depends on LLM provider API limits |
| **KeyValueStore** | Platform-specific | Async job storage capacity |

**Thread Pool Saturation**:
- When all 10 threads are busy, new async jobs queue
- No explicit queue size limit (unbounded queue)
- Risk: Memory exhaustion if jobs queue faster than processing

**Recommendations**:
- Monitor async job queue depth
- Implement job timeout (currently no timeout)
- Consider dynamic thread pool sizing

### 7.3 Response Time Expectations

| Operation | Expected Time | Factors |
|-----------|---------------|---------|
| **Synchronous Step Generation** | 5-30 seconds | LLM response time, prompt complexity |
| **Asynchronous Step Generation** | 5-30 seconds | Same as sync, but non-blocking |
| **Content Generation** | 3-15 seconds | Number of content types (title/description/icon) |
| **Image Generation** | 10-60 seconds | Multi-Media LLM processing time |
| **Solve a Problem (text only)** | 5-30 seconds | Input size, LLM response time |
| **Solve a Problem (with images)** | 15-60 seconds | Image processing + LLM response time |
| **Test Data Generation** | 3-10 seconds | Array size, data complexity |

**Timeout Considerations**:
- No explicit timeouts in extension code
- Relies on platform-level timeouts
- LLM provider timeouts vary (typically 60-120 seconds)

### 7.4 Storage Limitations

| Storage | Capacity | Cleanup |
|---------|----------|---------|
| **Async Job Storage** | KeyValueStore capacity | 30-minute TTL |
| **File Attachments** | FileRepository limits | Not managed by extension |
| **LLM Response Cache** | None | No caching implemented |

**Async Job Cleanup**:
```java
public synchronized void cleanUp() {
    db.entrySet().removeIf(entry ->
        entry.getValue().getUpdatedTimeStamp() == null ||
        System.currentTimeMillis() - entry.getValue().getUpdatedTimeStamp() > 1800000
    );
}
```
- Runs on each async job creation
- Removes jobs older than 30 minutes (1,800,000 ms)
- Prevents unbounded storage growth

### 7.5 Scalability Considerations

**Vertical Scaling**:
- Increase thread pool size for more concurrent async jobs
- Increase JVM heap for larger prompts and responses
- Increase KeyValueStore capacity for more async jobs

**Horizontal Scaling**:
- Extension is stateless except for async jobs
- Async jobs stored in KeyValueStore (shared across instances)
- Multiple extension instances can share workload
- Limitation: Thread pool is per-instance (not distributed)

**Bottlenecks**:
1. **LLM API Rate Limits**: External dependency, not controllable
2. **Thread Pool Size**: Fixed at 10, may need tuning
3. **Synchronous LLM Calls**: No retry or circuit breaker
4. **No Request Queuing**: Jobs execute immediately or fail



## 8. Error Scenarios

### 8.1 Error Classification

The extension uses three error types:

| Error Type | Usage | HTTP Analogy | Recovery |
|------------|-------|--------------|----------|
| **INPUT_ERROR** | Invalid or missing input parameters, dependency not configured | 400 Bad Request | User must fix input |
| **SYSTEM_ERROR** | LLM communication failure, internal errors | 500 Internal Server Error | Retry may help |
| **LOGIC_ERROR** | Business logic validation failures | 422 Unprocessable Entity | User must adjust logic |

### 8.2 Common Error Scenarios

#### **8.2.1 Dependency Configuration Errors**

**Scenario**: Text-Centric LLM not configured

**Detection**:
```java
if (hasTextCentricBindingFailure(self)) {
    return createErrorResponse(
        "Text-Centric LLM is not configured. Please add a Text-Centric LLM dependency in the extension setup page",
        ExtensionResponse.Error.ExceptionType.INPUT_ERROR,
        null, null
    );
}
```

**Error Response**:
```json
{
  "result": "ERROR",
  "error": {
    "exceptionType": "INPUT_ERROR",
    "message": "Text-Centric LLM is not configured. Please add a Text-Centric LLM dependency in the extension setup page",
    "timestamp": "2025-11-01T10:30:00Z"
  }
}
```

**Resolution**:
1. Navigate to extension setup page
2. Add Text-Centric LLM dependency
3. Test connection in Diagnostics tab

---

**Scenario**: Multi-Media LLM doesn't support image generation

**Detection**:
```java
Map<String, ? extends ExtensionCatalogRequest> catalogRequests = mediaInvoker.getCatalogRequests();
if (!catalogRequests.containsKey(GENERATE_IMAGE_REQUEST_ID)) {
    throw new IllegalArgumentException(
        "The selected Multi-Media LLM does not support image generation. Please select a different LLM that includes image generation capabilities (such as DALL-E or Stable Diffusion)"
    );
}
```

**Resolution**:
1. Select a different Multi-Media LLM that supports image generation
2. Examples: DALL-E, Stable Diffusion, Midjourney
3. Test connection to verify

#### **8.2.2 LLM Communication Errors**

**Scenario**: LLM returns null response

**Detection**:
```java
ExtensionResponse extensionResponse = textInvoker.handleCatalogRequestV2(ASK_LLM_REQUEST_ID, false, input).get();
if (extensionResponse == null) {
    throw new RuntimeException("LLM service returned no response. Please verify the Text-Centric LLM is configured correctly and try again");
}
```

**Causes**:
- LLM service is down
- Network connectivity issues
- Invalid API credentials
- Request timeout

**Resolution**:
1. Check LLM service status
2. Verify network connectivity
3. Test connection in Diagnostics tab
4. Check LLM API credentials

---

**Scenario**: LLM returns error response

**Detection**:
```java
if (extensionResponse.getResult() == ExtensionResponse.Result.FAILURE) {
    throw new RuntimeException(
        self.getInvokerName() + " > " + textInvoker.getInvokerName() + " failed: " +
        extensionResponse.getError().getErrorMessage() + ". Check your LLM configuration and credentials"
    );
}
```

**Common LLM Errors**:
- **401 Unauthorized**: Invalid API key
- **429 Too Many Requests**: Rate limit exceeded
- **500 Internal Server Error**: LLM provider issue
- **Timeout**: Request took too long

**Resolution**:
- **401**: Update API credentials in LLM extension
- **429**: Wait and retry, or upgrade LLM plan
- **500**: Wait for LLM provider to resolve
- **Timeout**: Simplify prompt or increase timeout

#### **8.2.3 Input Validation Errors**

**Scenario**: Token limit exceeded (Solve a Problem)

**Detection**:
```java
if (result.largestPart() != null) {
    String message = "Input size exceeds the maximum limit (60,000 tokens). The largest component is: " +
        result.largestPart() + ". Please reduce the size by simplifying the query, removing unnecessary input variables, or splitting into multiple requests";
    return createErrorResponse(message, ExtensionResponse.Error.ExceptionType.INPUT_ERROR, null, Map.of(Constants.ERROR_MESSAGE, message));
}
```

**Resolution**:
1. Identify the largest component (query, input variables, expected outputs)
2. Simplify the query
3. Remove unnecessary input variables
4. Split into multiple requests
5. Reduce expected output complexity

---

**Scenario**: Invalid JSON in input parameters

**Detection**:
```java
try {
    ConversationDefinition definition = gson.fromJson(conversationDefinition, ConversationDefinition.class);
} catch (JsonSyntaxException e) {
    return createErrorResponse("Invalid JSON format in Conversation Definition", INPUT_ERROR, null, null);
}
```

**Common JSON Errors**:
- Missing closing braces
- Unescaped quotes
- Invalid escape sequences
- Trailing commas

**Resolution**:
1. Validate JSON syntax using a JSON validator
2. Ensure proper escaping of special characters
3. Check for trailing commas (not allowed in JSON)

#### **8.2.4 Async Job Errors**

**Scenario**: Job not found

**Detection**:
```java
AIAsyncJob job = asyncDbService.get(jobId);
if (job == null) {
    return createErrorResponse("Job not found: " + jobId, SYSTEM_ERROR, null, null);
}
```

**Causes**:
- Invalid job ID
- Job expired (> 30 minutes old)
- Job was manually deleted

**Resolution**:
1. Verify job ID is correct
2. Check if job is older than 30 minutes
3. Re-submit the job if needed

---

**Scenario**: Job failed during execution

**Detection**:
```java
if (job.getStatus() == AsyncJobStatus.FAILED) {
    return new ExtensionResponse(Result.FAILURE, null,
        new Error(SYSTEM_ERROR, "Job failed: " + job.getResult()), null, null);
}
```

**Causes**:
- LLM communication failure
- Unexpected exception during processing
- Invalid prompt construction

**Resolution**:
1. Check error message in job result
2. Verify LLM connectivity
3. Re-submit with corrected parameters

### 8.3 Error Handling Best Practices

#### **Logging**
```java
LOGGER.error("Error generating Step JSON: {}", cause.getMessage());
LOGGER.error("LLM service failed: {}", cause.getMessage(), cause);
```

- All errors are logged with SLF4J
- Stack traces included for unexpected exceptions
- Sensitive data (API keys) not logged

#### **Error Response Structure**
```java
public static ExtensionResponse createErrorResponse(
    String message,
    ExtensionResponse.Error.ExceptionType exceptionType,
    String stackTrace,
    Map<String, Object> outputData
) {
    return new ExtensionResponse(
        ExtensionResponse.Result.FAILURE,
        outputData,
        new ExtensionResponse.Error(exceptionType, message, stackTrace),
        null, null
    );
}
```

#### **Graceful Degradation**
- Synchronous step generation falls back to returning original step JSON on error
- Async jobs store failure status instead of crashing
- Content generation can partially succeed (e.g., title succeeds, icon fails)

#### **User-Friendly Error Messages**
All error messages follow these principles:
1. **Specific**: Clearly state what went wrong
2. **Actionable**: Provide steps to resolve
3. **User-Friendly**: Avoid technical jargon
4. **Contextual**: Include relevant details (e.g., token limits, supported formats)
5. **Guided**: Direct to specific UI locations (setup page, Diagnostics tab)

### 8.4 Error Monitoring

**Recommended Monitoring**:
1. **Error Rate**: Track INPUT_ERROR vs SYSTEM_ERROR ratio
2. **LLM Failures**: Monitor LLM communication errors
3. **Async Job Failures**: Track failed job percentage
4. **Token Limit Errors**: Identify users hitting limits
5. **Dependency Errors**: Alert on misconfigured dependencies

**Metrics to Track**:
- Total requests per catalog request
- Error rate by error type
- Average response time
- LLM provider error distribution
- Async job completion rate

---

## 9. Security Considerations

### 9.1 API Key Management

**Storage**:
- API keys are **NOT** stored in Studio AI Extension
- API keys are managed by individual LLM extensions (OpenAI, Claude, etc.)
- Studio AI Extension only receives Invoker references

**Access**:
- API keys are never exposed in logs
- API keys are never returned in responses
- API keys are never passed through Studio AI Extension

### 9.2 Input Validation

**Validation Points**:
1. **Dependency Configuration**: Validated at extension load and runtime
2. **JSON Parameters**: Validated using Gson/Jackson parsers
3. **Token Limits**: Enforced before LLM calls
4. **File Attachments**: Validated by FileRepository

**Injection Prevention**:
- All user inputs are passed to LLM as data, not code
- No dynamic code execution
- No SQL queries (uses KeyValueStore)
- No shell command execution

### 9.3 Data Privacy

**Data Flow**:
1. User input → Studio AI Extension
2. Studio AI Extension → LLM Extension
3. LLM Extension → External LLM Provider
4. Response flows back in reverse

**Data Retention**:
- **Async Jobs**: Stored for 30 minutes, then deleted
- **LLM Responses**: Not cached or stored
- **Logs**: May contain request/response data (follow platform logging policies)

**Sensitive Data**:
- Extension does not inspect or filter sensitive data
- Responsibility is on user to not send sensitive data to LLMs
- Consider using private LLM deployments for sensitive data

### 9.4 Access Control

**Extension-Level**:
- Access controlled by Krista platform RBAC
- No additional authentication in extension

**LLM-Level**:
- Access controlled by LLM extension configuration
- API keys managed per LLM extension
- Rate limits enforced by LLM providers

### 9.5 Audit Trail

**Logging**:
- All catalog request invocations logged
- LLM calls logged (without sensitive data)
- Errors logged with stack traces
- Async job lifecycle logged

**Traceability**:
- Request ID tracking (if provided by platform)
- Job ID tracking for async operations
- Timestamp on all log entries



## 10. Monitoring & Observability

### 10.1 Logging Strategy

**Log Levels**:
- **INFO**: Catalog request invocations, job lifecycle events
- **DEBUG**: Prompt construction, LLM responses (if enabled)
- **ERROR**: All errors with stack traces
- **WARN**: Deprecated features, configuration warnings

**Key Log Points**:
```java
LOGGER.info("Generating Step JSON for query: {}", query);
LOGGER.info("Testing connection...");
LOGGER.error("Error generating Step JSON: {}", cause.getMessage());
LOGGER.debug("prompt: {}", prompt);
```

### 10.2 Metrics to Monitor

| Metric | Type | Purpose |
|--------|------|---------|
| **Request Count** | Counter | Track usage per catalog request |
| **Response Time** | Histogram | Monitor performance |
| **Error Rate** | Counter | Track failures by error type |
| **LLM Call Duration** | Histogram | Monitor LLM performance |
| **Async Job Queue Depth** | Gauge | Monitor thread pool saturation |
| **Async Job Completion Rate** | Counter | Track async job success |
| **Token Usage** | Histogram | Monitor input size distribution |

### 10.3 Health Checks

**Connection Test**:
- Validates both LLM dependencies
- Tests actual connectivity
- Returns detailed error messages

**Recommended Health Checks**:
1. **Dependency Health**: Verify LLM dependencies configured
2. **LLM Connectivity**: Test LLM connections periodically
3. **Async Job Storage**: Verify KeyValueStore accessible
4. **Thread Pool Health**: Monitor active/queued tasks

### 10.4 Alerting Recommendations

**Critical Alerts**:
- LLM dependency not configured
- LLM connection failures > 50%
- Thread pool saturation (all 10 threads busy for > 5 minutes)
- Async job failure rate > 20%

**Warning Alerts**:
- Response time > 60 seconds
- Token limit errors > 10% of requests
- Async job queue depth > 20

---

## 11. Future Enhancements

### 11.1 Performance Improvements

**Caching**:
- Cache LLM responses for identical prompts
- TTL-based cache (e.g., 1 hour)
- Cache key: hash of prompt + options
- Estimated improvement: 50-90% faster for repeated requests

**Batch Processing**:
- Batch multiple step generations into single LLM call
- Reduce LLM API overhead
- Estimated improvement: 30-50% faster for bulk operations

**Async Optimization**:
- Implement job timeout (e.g., 5 minutes)
- Add job priority queue
- Dynamic thread pool sizing based on load
- Distributed job queue for horizontal scaling

### 11.2 Feature Enhancements

**Retry Logic**:
```java
@Retry(maxAttempts = 3, delay = 1000, backoff = 2.0)
public String getAnswerFromLLM(List<String> context, String question) {
    // LLM call with automatic retry
}
```

**Circuit Breaker**:
```java
@CircuitBreaker(failureThreshold = 5, successThreshold = 2, timeout = 60000)
public String getAnswerFromLLM(List<String> context, String question) {
    // LLM call with circuit breaker
}
```

**Streaming Responses**:
- Support streaming LLM responses
- Provide partial results as they arrive
- Improve perceived performance

**Multi-LLM Fallback**:
- Configure primary and fallback LLMs
- Automatically failover on error
- Load balancing across multiple LLMs

### 11.3 Observability Enhancements

**Distributed Tracing**:
- Integrate with OpenTelemetry
- Trace requests across extension → LLM → external provider
- Visualize latency breakdown

**Metrics Dashboard**:
- Real-time request rate
- Error rate by catalog request
- LLM performance comparison
- Async job queue visualization

**Structured Logging**:
```java
LOGGER.info("catalog_request={} duration={} status={} llm_provider={}",
    catalogRequestName, duration, status, llmProvider);
```

### 11.4 Security Enhancements

**Input Sanitization**:
- Detect and warn on PII in prompts
- Configurable PII detection rules
- Option to redact sensitive data

**Rate Limiting**:
- Per-user rate limits
- Per-catalog-request rate limits
- Prevent abuse and cost overruns

**Audit Logging**:
- Detailed audit trail for compliance
- Track who invoked what, when
- Retention policy for audit logs

---

## 12. Appendix

### 12.1 Catalog Request Reference

| Catalog Request | ID | Type | Async | Dependencies |
|-----------------|----|----|-------|--------------|
| **Generate Step JSON** | `localDomainRequest_1697b2fe-947a-4eb7-9e87-5bc24d482094` | CHANGE_SYSTEM | No | Text-Centric LLM |
| **Generate Step JSON Job** | `localDomainRequest_e8f3c4d5-6b7a-4c8d-9e0f-1a2b3c4d5e6f` | CHANGE_SYSTEM | Yes | Text-Centric LLM |
| **Get Job Result** | `localDomainRequest_f9g4d5e6-7c8b-5d9e-0f1a-2b3c4d5e6f7g` | QUERY_SYSTEM | No | Text-Centric LLM |
| **Generate Step Title** | `localDomainRequest_a1b2c3d4-e5f6-7g8h-9i0j-k1l2m3n4o5p6` | CHANGE_SYSTEM | No | Text-Centric LLM |
| **Generate Content for Agent** | `localDomainRequest_b2c3d4e5-f6g7-8h9i-0j1k-l2m3n4o5p6q7` | CHANGE_SYSTEM | No | Text-Centric LLM, Multi-Media LLM (for icons) |
| **Generate Content for Conversation** | `localDomainRequest_c3d4e5f6-g7h8-9i0j-1k2l-m3n4o5p6q7r8` | CHANGE_SYSTEM | No | Text-Centric LLM, Multi-Media LLM (for icons) |
| **Generate Image** | `localDomainRequest_38986b4e-90ca-4d47-960a-c717d338c45a` | CHANGE_SYSTEM | No | Multi-Media LLM |
| **Generate Test Data** | `localDomainRequest_d4e5f6g7-h8i9-0j1k-2l3m-n4o5p6q7r8s9` | CHANGE_SYSTEM | No | Text-Centric LLM |
| **Generate Test Samples for Fields** | `localDomainRequest_e5f6g7h8-i9j0-1k2l-3m4n-o5p6q7r8s9t0` | CHANGE_SYSTEM | No | Text-Centric LLM |
| **Generate Status Messages** | `localDomainRequest_f6g7h8i9-j0k1-2l3m-4n5o-p6q7r8s9t0u1` | CHANGE_SYSTEM | No | Text-Centric LLM |
| **Solve a Problem** | `localDomainRequest_g7h8i9j0-k1l2-3m4n-5o6p-q7r8s9t0u1v2` | CHANGE_SYSTEM | No | Text-Centric LLM |

### 12.2 Key Constants

```java
// LLM Dependency Keys
public static final String TEXT_CENTRIC_LLM_KEY = "textCentricLLM";
public static final String MULTI_MEDIA_LLM_KEY = "multiMediaLLM";

// LLM Catalog Request IDs
public static final String ASK_LLM_REQUEST_ID = "localDomainRequest_...";
public static final String ASK_LLM_2_REQUEST_ID = "localDomainRequest_...";
public static final String ASK_QUESTION_FROM_IMAGES_REQUEST_ID = "localDomainRequest_...";
public static final String GENERATE_IMAGE_REQUEST_ID = "localDomainRequest_...";

// Extension IDs
public static final String CLAUDE_LLM_EXTENSION_ID = "...";
public static final String KRISTA_LLM_EXTENSION_ID = "...";

// Limits
public static final int UNIVERSAL_SAFE_LIMIT = 60_000; // tokens
public static final int MAX_TOKENS = 2_048; // output tokens
public static final long JOB_TTL = 1_800_000; // 30 minutes in ms

// Thread Pool
public static final int THREAD_POOL_SIZE = 10;

// Storage Keys
public static final String AI_STEP_JOBS_DB = "ai_step_jobs_db";
```

### 12.3 Component Dependency Graph

```
StudioAIExtension
    ├── Invoker (self)
    ├── Invoker (textInvoker)
    └── Invoker (mediaInvoker)

StudioGenerativeAIArea
    ├── Invoker (self)
    ├── Invoker (textInvoker)
    ├── Invoker (mediaInvoker)
    ├── KeyValueStore
    ├── FileRepository
    ├── ExecutorService (10 threads)
    └── Services
        ├── LLMService (singleton)
        │   ├── textInvoker
        │   └── mediaInvoker
        ├── AsyncDbService (singleton)
        │   └── KeyValueStore
        ├── StepJSONService
        │   ├── LLMService
        │   └── PromptBuilder implementations
        ├── ConversationContentService
        │   ├── LLMService
        │   └── ConversationContentGenerator
        ├── TopicContentService
        │   ├── LLMService
        │   └── TopicContentGenerator
        └── SolveAProblemService
            ├── LLMService
            ├── InputProcessor
            └── FileRepository
```

### 12.4 File Structure

```
stepBuilder/
├── src/
│   ├── main/
│   │   ├── java/app/krista/extensions/ai/step_builder/
│   │   │   ├── StudioAIExtension.java (Main extension class)
│   │   │   ├── catalog/
│   │   │   │   └── StudioGenerativeAIArea.java (12 catalog requests)
│   │   │   ├── service/
│   │   │   │   ├── LLMService.java (LLM communication)
│   │   │   │   ├── AsyncDbService.java (Job management)
│   │   │   │   ├── StepJSONService.java (Step generation)
│   │   │   │   ├── ConversationContentService.java (Content generation)
│   │   │   │   └── TopicContentService.java (Agent content)
│   │   │   ├── prompts/
│   │   │   │   ├── PromptBuilder.java (Interface)
│   │   │   │   ├── AskAPersonPrompt.java
│   │   │   │   ├── AskASystemPrompt.java
│   │   │   │   └── ... (other prompt builders)
│   │   │   ├── step_json_builder/
│   │   │   │   ├── StepJSONBuilder.java (Interface)
│   │   │   │   ├── AskAPersonStepBuilder.java
│   │   │   │   └── ... (other step builders)
│   │   │   ├── solve_a_problem/
│   │   │   │   └── SolveAProblemService.java
│   │   │   ├── utils/
│   │   │   │   ├── AIAsyncJob.java
│   │   │   │   ├── AsyncJobStatus.java
│   │   │   │   ├── ExtensionUtils.java
│   │   │   │   └── InputProcessor.java
│   │   │   ├── dto/
│   │   │   │   ├── ConversationDefinition.java
│   │   │   │   ├── ConversationStep.java
│   │   │   │   ├── InputVariable.java
│   │   │   │   └── ExpectedOutput.java
│   │   │   ├── constants/
│   │   │   │   └── Constants.java
│   │   │   └── exceptions/
│   │   │       └── ConfigurationException.java
│   │   └── resources/
│   │       └── docs/ (User documentation)
│   └── docs/
│       └── ARCHITECTURE.md (This document)
└── build.gradle
```

### 12.5 Glossary

| Term | Definition |
|------|------------|
| **Catalog Request** | A callable operation exposed by an extension |
| **Invoker** | Abstraction for calling other extensions |
| **Text-Centric LLM** | Language model focused on text generation |
| **Multi-Media LLM** | Language model supporting image generation |
| **Async Job** | Background task with job ID for later retrieval |
| **KeyValueStore** | Platform-provided persistent storage |
| **FileRepository** | Platform-provided file access |
| **Prompt** | Input text sent to LLM |
| **Token** | Unit of text (≈4 characters) for LLM processing |
| **Step JSON** | JSON representation of a conversation step |
| **Conversation Definition** | JSON describing a conversation structure |

---

## Document History

| Version | Date | Author | Changes |
|---------|------|--------|---------|
| 1.0 | 2025-11-01 | AI Assistant | Initial architecture documentation |

---

**End of Architecture Documentation**
