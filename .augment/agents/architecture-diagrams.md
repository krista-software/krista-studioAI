# Bi-Directional Step Generation - Architecture Diagrams

This document contains visual architecture diagrams for the bi-directional step generation system.

---

## 1. High-Level System Architecture

```
┌─────────────────────────────────────────────────────────────────────┐
│                          STUDIO UI (Authoring Tool)                  │
│  ┌──────────────────────────────────────────────────────────────┐  │
│  │  8 Step Types:                                                │  │
│  │  1. System Trigger (CST_1020) ⭐ Starter                      │  │
│  │  2. Person Makes A Request (CST_1010) ⭐ Starter              │  │
│  │  3. Ask A Person (CST_1040)                                   │  │
│  │  4. Inform A Person (CST_1030)                                │  │
│  │  5. Ask A System (CST_1050)                                   │  │
│  │  6. Make A Decision (CST_1070)                                │  │
│  │  7. Loop (CST_1100)                                           │  │
│  │  8. Manage Information (CST_1130)                             │  │
│  └──────────────────────────────────────────────────────────────┘  │
└─────────────────────────────────────────────────────────────────────┘
                                    │
                                    ▼
                    User selects step type + enters query
                                    │
                                    ▼
┌─────────────────────────────────────────────────────────────────────┐
│                        BACKEND PLATFORM                              │
│  - Receives request from Studio UI                                  │
│  - Loads conversation definition from database                      │
│  - Forwards request to StudioAI Extension                           │
└─────────────────────────────────────────────────────────────────────┘
                                    │
                                    ▼
┌─────────────────────────────────────────────────────────────────────┐
│                    STUDIOAI EXTENSION PLUGIN                         │
│  ┌───────────────────────────────────────────────────────────────┐ │
│  │  PHASE 1: ANALYSIS (Bi-directional Q&A)                       │ │
│  │  ┌─────────────────────────────────────────────────────────┐ │ │
│  │  │  StepJSONService.analyzeStepGeneration()                 │ │ │
│  │  │  - Load analysis prompt (e.g., ask_a_person_analysis.txt)│ │ │
│  │  │  - Call LLM with multi-turn conversation                 │ │ │
│  │  │  - Handle QUESTION (USER) → Ask user                     │ │ │
│  │  │  - Handle QUESTION (SYSTEM) → Fetch data internally      │ │ │
│  │  │  - Return CONFIRMED with summary                         │ │ │
│  │  └─────────────────────────────────────────────────────────┘ │ │
│  └───────────────────────────────────────────────────────────────┘ │
│                                                                      │
│  ┌───────────────────────────────────────────────────────────────┐ │
│  │  PHASE 2: GENERATION                                          │ │
│  │  ┌─────────────────────────────────────────────────────────┐ │ │
│  │  │  StepJSONService.generateStepJSONFromAnalysis()          │ │ │
│  │  │  - Process inline ManageInfo (if needed)                 │ │ │
│  │  │  - Enrich context with new variables                     │ │ │
│  │  │  - Load main prompt (e.g., ask_a_person.txt)             │ │ │
│  │  │  - Call LLM for step generation                          │ │ │
│  │  │  - Build final step JSON                                 │ │ │
│  │  └─────────────────────────────────────────────────────────┘ │ │
│  └───────────────────────────────────────────────────────────────┘ │
└─────────────────────────────────────────────────────────────────────┘
                                    │
                                    ▼
                          Return generated step JSON
                                    │
                                    ▼
┌─────────────────────────────────────────────────────────────────────┐
│                        BACKEND PLATFORM                              │
│  - Store generated step in database                                 │
│  - Return success to Studio UI                                      │
└─────────────────────────────────────────────────────────────────────┘
```

---

## 2. Two-Phase Generation Flow

```
┌─────────────────────────────────────────────────────────────────────┐
│                         PHASE 1: ANALYSIS                            │
└─────────────────────────────────────────────────────────────────────┘

User Query: "ask user for email"
        │
        ▼
┌──────────────────────────────────────┐
│  AnalysisPromptProviderFactory       │
│  - Get analysis prompt for step type │
│  - ask_a_person_analysis.txt         │
└──────────────────────────────────────┘
        │
        ▼
┌──────────────────────────────────────┐
│  LLM Call (Multi-turn Conversation)  │
│  - System Prompt: Analysis prompt    │
│  - User Message: Query               │
│  - Conversation History: []          │
└──────────────────────────────────────┘
        │
        ▼
┌──────────────────────────────────────┐
│  LLM Response                        │
└──────────────────────────────────────┘
        │
        ├─────────────────┬─────────────────┬─────────────────┐
        ▼                 ▼                 ▼                 ▼
┌──────────────┐  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐
│  QUESTION    │  │  QUESTION    │  │  CONFIRMED   │  │  CONFIRMED   │
│  (USER)      │  │  (SYSTEM)    │  │  (No Inline) │  │  (Inline)    │
└──────────────┘  └──────────────┘  └──────────────┘  └──────────────┘
        │                 │                 │                 │
        ▼                 ▼                 │                 │
┌──────────────┐  ┌──────────────┐         │                 │
│ Ask User     │  │ Fetch System │         │                 │
│ for Missing  │  │ Data:        │         │                 │
│ Information  │  │ - Entities   │         │                 │
│              │  │ - Requests   │         │                 │
└──────────────┘  └──────────────┘         │                 │
        │                 │                 │                 │
        └────────┬────────┘                 │                 │
                 ▼                          │                 │
        ┌──────────────────┐                │                 │
        │ Add to History   │                │                 │
        │ Call LLM Again   │                │                 │
        └──────────────────┘                │                 │
                 │                          │                 │
                 └──────────────────────────┴─────────────────┘
                                            │
                                            ▼
                                ┌──────────────────────┐
                                │  AnalysisResponse    │
                                │  - status: CONFIRMED │
                                │  - inlineManageInfo  │
                                │  - mainStep          │
                                └──────────────────────┘
                                            │
                                            ▼
┌─────────────────────────────────────────────────────────────────────┐
│                         PHASE 2: GENERATION                          │
└─────────────────────────────────────────────────────────────────────┘

                                AnalysisResponse
                                            │
                                            ▼
                        ┌───────────────────────────────────┐
                        │  Inline ManageInfo Needed?        │
                        └───────────────────────────────────┘
                                    │           │
                            YES ────┘           └──── NO
                             │                       │
                             ▼                       │
                ┌──────────────────────────┐         │
                │ InlineManageInfoService  │         │
                │ - Process inline query   │         │
                │ - Extract variables      │         │
                │ - Enrich context         │         │
                └──────────────────────────┘         │
                             │                       │
                             └───────────┬───────────┘
                                         ▼
                            ┌──────────────────────────┐
                            │  PromptProviderFactory   │
                            │  - Get main step prompt  │
                            │  - ask_a_person.txt      │
                            └──────────────────────────┘
                                         │
                                         ▼
                            ┌──────────────────────────┐
                            │  LLM Call                │
                            │  - System: Main prompt   │
                            │  - User: Main query      │
                            └──────────────────────────┘
                                         │
                                         ▼
                            ┌──────────────────────────┐
                            │  StepJSONBuilder         │
                            │  - Parse LLM response    │
                            │  - Build final JSON      │
                            └──────────────────────────┘
                                         │
                                         ▼
                                  Final Step JSON
```

---

## 3. Component Architecture

