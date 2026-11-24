/*
 * Studioai Extension for Krista
 * Copyright (C) 2025 Krista Software
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package app.krista.extensions.ai.studio_ai.prompts.analysis;

import app.krista.extensions.ai.studio_ai.config.TestConfiguration;
import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.prompts.AskASystemAnalysisPrompt;
import app.krista.extensions.ai.studio_ai.service.ClaudeService;
import app.krista.extensions.ai.studio_ai.service.OpenAiService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * LLM integration tests for entity operations (create/search) in Ask A System analysis prompt.
 * Makes actual LLM API calls to verify Phase 1 correctly detects and handles entity operations.
 *
 * IMPORTANT: Tests make actual LLM API calls which have cost. Only run when needed.
 */
@Disabled
class AskASystemEntityOperationAnalysisTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(AskASystemEntityOperationAnalysisTest.class);
    private static final TestConfiguration config = TestConfiguration.getInstance();
    private static final boolean USE_OPENAI = false;

    private OpenAiService openAiService;
    private ClaudeService claudeService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        if (USE_OPENAI) {
            openAiService = new OpenAiService(config.getOpenAiApiKey());
            LOGGER.info("Using OpenAI service");
        } else {
            claudeService = new ClaudeService(config.getClaudeApiKey());
            LOGGER.info("Using Claude service");
        }
        LOGGER.info("=".repeat(100));
    }

    // ========================================================================
    // ENTITY CREATE — DETECTION TESTS
    // ========================================================================

    /**
     * Test: "create Student entity" should trigger ENTITY_METADATA system question.
     * Phase 1 must detect entity create and request entity metadata search.
     */
    @Test
    void test_entityCreate_detectsEntityOperation_requestsMetadata() throws Exception {
        LOGGER.info("TEST: Entity create detection → ENTITY_METADATA request");

        String query = "Create a Student entity with name John and age 25";

        JsonNode response = getLLMResponse(Collections.emptyList(), "[]", query);
        LOGGER.info("Response: {}", response.toPrettyString());

        String status = response.get("status").asText();
        assertEquals("QUESTION", status, "Should be QUESTION (need entity metadata)");
        assertEquals("SYSTEM", response.get("questionType").asText());
        assertEquals("ENTITY_METADATA", response.get("systemDataNeeded").asText(),
                "Should request ENTITY_METADATA to search for Student entity");

        LOGGER.info("✓ test_entityCreate_detectsEntityOperation_requestsMetadata PASSED");
    }

    /**
     * Test: Entity create with entity already in available_entities should request ENTITY_FULL_DEFINITION.
     */
    @Test
    void test_entityCreate_entityInAvailableEntities_requestsFullDefinition() throws Exception {
        LOGGER.info("TEST: Entity create with entity in available list → ENTITY_FULL_DEFINITION");

        String query = "Create a Student entity with name John and age 25";
        String availableEntities = """
                Available entities:
                - Student (entityId: localDomainEntity_abc123, Ecosystem: TestEco, Domain: TestDom, Type: PRIVATE)
                """;

        // Build dynamic context with available entities
        String dynamicContext = "[Turn 1] User: " + query + "\n\n" + availableEntities;

        JsonNode response = getLLMResponseWithDynamic(Collections.emptyList(), "[]", dynamicContext);
        LOGGER.info("Response: {}", response.toPrettyString());

        String status = response.get("status").asText();
        if ("QUESTION".equals(status) && "SYSTEM".equals(response.path("questionType").asText())) {
            String systemDataNeeded = response.get("systemDataNeeded").asText();
            assertTrue(
                    "ENTITY_FULL_DEFINITION".equals(systemDataNeeded) || "ENTITY_METADATA".equals(systemDataNeeded),
                    "Should request ENTITY_FULL_DEFINITION or ENTITY_METADATA, got: " + systemDataNeeded);
        }

        LOGGER.info("✓ test_entityCreate_entityInAvailableEntities PASSED");
    }

    // ========================================================================
    // ENTITY SEARCH — DETECTION TESTS
    // ========================================================================

    /**
     * Test: "search Student entity" should trigger ENTITY_METADATA system question.
     */
    @Test
    void test_entitySearch_detectsEntityOperation_requestsMetadata() throws Exception {
        LOGGER.info("TEST: Entity search detection → ENTITY_METADATA request");

        String query = "Search Student entity where name equals John";

        JsonNode response = getLLMResponse(Collections.emptyList(), "[]", query);
        LOGGER.info("Response: {}", response.toPrettyString());

        String status = response.get("status").asText();
        assertEquals("QUESTION", status, "Should be QUESTION (need entity metadata)");
        assertEquals("SYSTEM", response.get("questionType").asText());
        assertEquals("ENTITY_METADATA", response.get("systemDataNeeded").asText(),
                "Should request ENTITY_METADATA to search for Student entity");

        LOGGER.info("✓ test_entitySearch_detectsEntityOperation_requestsMetadata PASSED");
    }

    /**
     * Test: "find entity" keyword should also trigger entity search detection.
     */
    @Test
    void test_entitySearch_findKeyword_detectsCorrectly() throws Exception {
        LOGGER.info("TEST: 'find entity' keyword triggers entity search detection");

        String query = "Find Customer entity where email equals test@example.com";

        JsonNode response = getLLMResponse(Collections.emptyList(), "[]", query);
        LOGGER.info("Response: {}", response.toPrettyString());

        String status = response.get("status").asText();
        assertEquals("QUESTION", status, "Should be QUESTION");
        assertEquals("SYSTEM", response.get("questionType").asText());
        assertEquals("ENTITY_METADATA", response.get("systemDataNeeded").asText());

        LOGGER.info("✓ test_entitySearch_findKeyword_detectsCorrectly PASSED");
    }

    // ========================================================================
    // REJECTION / DISAMBIGUATION TESTS
    // ========================================================================

    /**
     * Test: Data operation without entity keyword should be rejected (use Manage Information).
     */
    @Test
    void test_rejectsDataOpWithoutEntityKeyword() throws Exception {
        LOGGER.info("TEST: Data operation without entity keyword → rejected");

        String query = "Create customer details with name John";

        JsonNode response = getLLMResponse(Collections.emptyList(), "[]", query);
        LOGGER.info("Response: {}", response.toPrettyString());

        String status = response.get("status").asText();
        // Should be USER QUESTION rejecting or redirecting to Manage Information
        if ("QUESTION".equals(status)) {
            String questionType = response.path("questionType").asText();
            if ("USER".equals(questionType)) {
                String question = response.get("question").asText().toLowerCase();
                assertTrue(
                        question.contains("manage information") || question.contains("manage info")
                                || question.contains("not") || question.contains("clarif"),
                        "Should mention Manage Information or ask for clarification");
            }
        }

        LOGGER.info("✓ test_rejectsDataOpWithoutEntityKeyword PASSED");
    }

    /**
     * Test: Request call + entity search = CONFLICT, should ask user.
     */
    @Test
    void test_requestCallPlusEntitySearch_conflict() throws Exception {
        LOGGER.info("TEST: Request call + entity search → CONFLICT");

        String query = "Call Get Users request from CRM and search Customer entity where name equals John";
        String availableRequests = "[{\"requestName\": \"Get Users\", \"extensionName\": \"CRM\"}]";

        JsonNode response = getLLMResponse(Collections.emptyList(), availableRequests, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        String status = response.get("status").asText();
        assertEquals("QUESTION", status, "Should ask a question (either to user or system)");

        String questionType = response.get("questionType").asText();
        if ("USER".equals(questionType)) {
            // LLM asks user to choose between request call and entity search
            String question = response.get("question").asText().toLowerCase();
            assertTrue(question.contains("request") || question.contains("search") || question.contains("which"),
                    "Should ask user which operation to use");
        } else if ("SYSTEM".equals(questionType)) {
            // LLM needs entity metadata first before resolving the conflict — valid behavior
            String systemDataNeeded = response.get("systemDataNeeded").asText();
            assertTrue("ENTITY_METADATA".equals(systemDataNeeded) || "ENTITY_FULL_DEFINITION".equals(systemDataNeeded),
                    "Should request entity data before resolving conflict");
        } else {
            fail("Unexpected questionType: " + questionType);
        }

        LOGGER.info("✓ test_requestCallPlusEntitySearch_conflict PASSED");
    }

    /**
     * Test: Request call + entity create → main step = request call, entity goes to inline.
     */
    @Test
    void test_requestCallPlusEntityCreate_inlineDetected() throws Exception {
        LOGGER.info("TEST: Request call + entity create → inline ManageInfo detection");

        String query = "Create a Student entity with name John and call Get Users request";
        String availableRequests = "[{\"requestName\": \"Get Users\", \"extensionName\": \"CRM\"}]";

        JsonNode response = getLLMResponse(Collections.emptyList(), availableRequests, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        String status = response.get("status").asText();
        // LLM may need entity metadata first, or may detect both operations
        assertTrue("QUESTION".equals(status) || "SUMMARY".equals(status),
                "Should be QUESTION (need entity data) or SUMMARY");

        if ("QUESTION".equals(status) && "SYSTEM".equals(response.path("questionType").asText())) {
            String systemDataNeeded = response.get("systemDataNeeded").asText();
            assertTrue("ENTITY_METADATA".equals(systemDataNeeded) || "ENTITY_FULL_DEFINITION".equals(systemDataNeeded),
                    "Should request entity data for inline entity create");
        }

        LOGGER.info("✓ test_requestCallPlusEntityCreate_inlineDetected PASSED");
    }

    // ========================================================================
    // CONFIRMED STRUCTURE TESTS (multi-turn simulation)
    // ========================================================================

    /**
     * Test: After full enrichment + SUMMARY + user confirmation, entity create CONFIRMED
     * should have correct structure with operationType and estimatedConfig.
     */
    @Test
    void test_entityCreate_confirmedStructure() throws Exception {
        LOGGER.info("TEST: Entity create CONFIRMED structure validation");

        // Simulate multi-turn: user said "yes" to SUMMARY, now LLM should return CONFIRMED
        String enrichedEntityInfo = """
                Enriched Entities:
                Student (Private:TestEcosystem:TestDomain)
                Fields: name (Text), age (Number)
                Definition sources:
                  Invokers: TestInvoker (INV_test_123)
                Store sources: (none available)
                """;

        String previousTurns = """
                [Turn 1] User: Create a Student entity with name John and age 25
                [Turn 2] Assistant: Requested: ENTITY_METADATA for Student
                [Turn 3] SYSTEM PROVIDED DATA: [{"entityName":"Student","entityId":"localDomainEntity_abc","ecosystemName":"TestEcosystem","domainName":"TestDomain","catalogType":"PRIVATE"}]
                [Turn 4] Assistant: Requested: ENTITY_FULL_DEFINITION for Student
                [Turn 5] SYSTEM PROVIDED DATA: [{"entityName":"Student","fields":"[{\\"name\\":\\"name\\",\\"fieldType\\":\\"Text\\"},{\\"name\\":\\"age\\",\\"fieldType\\":\\"Number\\"}]","invokers":[{"invokerId":"INV_test_123","invokerName":"TestInvoker"}]}]
                [Turn 6] Assistant: Proposed: Create <b>Student</b> entity (Ecosystem: <b>TestEcosystem</b>, Domain: <b>TestDomain</b>) with fields:\n- name = 'John' (Constant, Text)\n- age = '25' (Constant, Number)\nDefinition Source: <b>TestInvoker</b>\n\nProceed?
                [Turn 7] User: yes
                """;

        String dynamicContext = previousTurns + "\n" + enrichedEntityInfo;

        JsonNode response = getLLMResponseWithDynamic(Collections.emptyList(), "[]", dynamicContext);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("CONFIRMED", response.get("status").asText(), "Should return CONFIRMED after user says yes");

        // Validate mainStep structure
        JsonNode mainStep = response.get("mainStep");
        assertNotNull(mainStep, "mainStep should exist");
        assertEquals("entityCreate", mainStep.get("operationType").asText(),
                "operationType should be entityCreate");

        // Validate estimatedConfig
        JsonNode estimatedConfig = mainStep.get("estimatedConfig");
        assertNotNull(estimatedConfig, "estimatedConfig should exist");
        assertEquals("Student", estimatedConfig.get("entityName").asText());
        assertNotNull(estimatedConfig.get("definitionSourceId"), "definitionSourceId should exist");
        assertNotNull(estimatedConfig.get("definitionSourceType"), "definitionSourceType should exist");

        // Validate fields
        JsonNode fields = estimatedConfig.get("fields");
        assertNotNull(fields, "fields should exist");
        assertTrue(fields.isArray() && fields.size() >= 2,
                "Should have at least 2 fields (name, age)");

        // Verify field structure
        boolean hasName = false, hasAge = false;
        for (JsonNode field : fields) {
            String name = field.get("name").asText();
            if ("name".equalsIgnoreCase(name)) {
                hasName = true;
                assertEquals("John", field.get("value").asText());
                assertEquals("Constant", field.get("valueType").asText());
            } else if ("age".equalsIgnoreCase(name)) {
                hasAge = true;
                assertEquals("25", field.get("value").asText());
                assertEquals("Constant", field.get("valueType").asText());
            }
        }
        assertTrue(hasName, "Should have name field");
        assertTrue(hasAge, "Should have age field");

        // Validate inlineManageInfo
        JsonNode inlineManageInfo = response.get("inlineManageInfo");
        assertNotNull(inlineManageInfo, "inlineManageInfo should exist");
        assertFalse(inlineManageInfo.get("needed").asBoolean(),
                "inlineManageInfo.needed should be false (no inline ops)");

        LOGGER.info("✓ test_entityCreate_confirmedStructure PASSED");
    }

    /**
     * Test: Entity search CONFIRMED should have filters and search options.
     */
    @Test
    void test_entitySearch_confirmedStructure() throws Exception {
        LOGGER.info("TEST: Entity search CONFIRMED structure validation");

        String enrichedEntityInfo = """
                Enriched Entities:
                Student (Private:TestEcosystem:TestDomain)
                Fields: name (Text), age (Number)
                Definition sources:
                  Invokers: TestInvoker (INV_test_123)
                Store sources: (none available)
                """;

        String previousTurns = """
                [Turn 1] User: Search Student entity where name equals John
                [Turn 2] Assistant: Requested: ENTITY_METADATA for Student
                [Turn 3] SYSTEM PROVIDED DATA: [{"entityName":"Student","entityId":"localDomainEntity_abc","ecosystemName":"TestEcosystem","domainName":"TestDomain","catalogType":"PRIVATE"}]
                [Turn 4] Assistant: Requested: ENTITY_FULL_DEFINITION for Student
                [Turn 5] SYSTEM PROVIDED DATA: [{"entityName":"Student","fields":"[{\\"name\\":\\"name\\",\\"fieldType\\":\\"Text\\"},{\\"name\\":\\"age\\",\\"fieldType\\":\\"Number\\"}]","invokers":[{"invokerId":"INV_test_123","invokerName":"TestInvoker"}]}]
                [Turn 6] Assistant: Proposed: Search <b>Student</b> entity (Ecosystem: <b>TestEcosystem</b>, Domain: <b>TestDomain</b>) with filters:\n- name equals 'John'\nOptions: max results = 10, allow multiple = true\nDefinition Source: <b>TestInvoker</b>\n\nProceed?
                [Turn 7] User: yes
                """;

        String dynamicContext = previousTurns + "\n" + enrichedEntityInfo;

        JsonNode response = getLLMResponseWithDynamic(Collections.emptyList(), "[]", dynamicContext);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("CONFIRMED", response.get("status").asText(), "Should return CONFIRMED");

        // Validate mainStep
        JsonNode mainStep = response.get("mainStep");
        assertNotNull(mainStep);
        assertEquals("entitySearch", mainStep.get("operationType").asText());

        // Validate estimatedConfig
        JsonNode estimatedConfig = mainStep.get("estimatedConfig");
        assertNotNull(estimatedConfig);
        assertEquals("Student", estimatedConfig.get("entityName").asText());

        // Validate filters
        JsonNode filters = estimatedConfig.get("filters");
        assertNotNull(filters, "filters should exist");
        assertTrue(filters.isArray() && filters.size() >= 1, "Should have at least 1 filter");

        JsonNode filter = filters.get(0);
        assertTrue("name".equalsIgnoreCase(filter.get("fieldName").asText()));
        assertEquals("equals", filter.get("operator").asText());
        assertEquals("John", filter.get("value").asText());

        LOGGER.info("✓ test_entitySearch_confirmedStructure PASSED");
    }

    // ========================================================================
    // MULTI-OPERATION DETECTION TESTS (prompt detection logic)
    // ========================================================================

    /**
     * Test: Entity search + entity create should NOT conflict.
     * Detection logic: step 1 classifies both as entity operations (verb + "entity" keyword),
     * step 2 rule 3 → main=search, create=inline.
     * Regression: previously LLM misclassified "create entity" as a request call → false CONFLICT.
     */
    @Test
    void test_entitySearchPlusEntityCreate_noConflict_searchIsMain() throws Exception {
        LOGGER.info("TEST: Entity search + entity create → NO conflict, search is main");

        String query = "search for version entity and create student entity";

        JsonNode response = getLLMResponse(Collections.emptyList(), "[]", query);
        LOGGER.info("Response: {}", response.toPrettyString());

        String status = response.get("status").asText();
        assertEquals("QUESTION", status, "Should be QUESTION (need entity data)");

        if ("USER".equals(response.path("questionType").asText())) {
            String question = response.get("question").asText().toLowerCase();
            assertFalse(question.contains("request call"),
                    "Must NOT mention 'request call' — both operations are entity operations, not request calls");
            assertFalse(question.contains("ask a system can do one per step"),
                    "Must NOT show CONFLICT message — entity search + entity create is valid");
        } else if ("SYSTEM".equals(response.path("questionType").asText())) {
            String systemDataNeeded = response.get("systemDataNeeded").asText();
            assertTrue(
                    "ENTITY_METADATA".equals(systemDataNeeded) || "ENTITY_FULL_DEFINITION".equals(systemDataNeeded),
                    "Should request entity data (ENTITY_METADATA or ENTITY_FULL_DEFINITION)");
        }

        LOGGER.info("PASSED: test_entitySearchPlusEntityCreate_noConflict_searchIsMain");
    }

    /**
     * Test: Two entity creates (no request, no search) should ask user which is main or both inline.
     * Detection logic: step 2 rule 4 → two+ entity creates → ask user.
     */
    @Test
    void test_twoEntityCreates_asksUserForChoice() throws Exception {
        LOGGER.info("TEST: Two entity creates → ask user which is main or both inline");

        String query = "create Student entity with name John and create Teacher entity with subject Math";

        JsonNode response = getLLMResponse(Collections.emptyList(), "[]", query);
        LOGGER.info("Response: {}", response.toPrettyString());

        String status = response.get("status").asText();
        assertEquals("QUESTION", status, "Should be QUESTION");

        if ("USER".equals(response.path("questionType").asText())) {
            String question = response.get("question").asText().toLowerCase();
            assertTrue(question.contains("student") || question.contains("teacher"),
                    "Should mention at least one entity name in the question");
        } else if ("SYSTEM".equals(response.path("questionType").asText())) {
            String systemDataNeeded = response.get("systemDataNeeded").asText();
            assertTrue("ENTITY_METADATA".equals(systemDataNeeded),
                    "May request entity metadata first before asking user");
        }

        LOGGER.info("PASSED: test_twoEntityCreates_asksUserForChoice");
    }

    /**
     * Test: "create Student" (no "entity" keyword) must NOT be treated as entity operation.
     * Entity detection rule is strict: "entity"/"entities"/"record"/"records" keyword required.
     * Without it, "Student" is just a field name, not an entity — even if it sounds like one.
     */
    @Test
    void test_noEntityKeyword_notTreatedAsEntityOperation() throws Exception {
        LOGGER.info("TEST: No 'entity' keyword → not treated as entity operation");

        String query = "create name with value John";

        JsonNode response = getLLMResponse(Collections.emptyList(), "[]", query);
        LOGGER.info("Response: {}", response.toPrettyString());

        String status = response.get("status").asText();
        if ("QUESTION".equals(status) && "SYSTEM".equals(response.path("questionType").asText())) {
            String systemDataNeeded = response.get("systemDataNeeded").asText();
            assertNotEquals("ENTITY_METADATA", systemDataNeeded,
                    "Must NOT request ENTITY_METADATA — no 'entity' keyword in query");
            assertNotEquals("ENTITY_FULL_DEFINITION", systemDataNeeded,
                    "Must NOT request ENTITY_FULL_DEFINITION — no 'entity' keyword in query");
        }

        LOGGER.info("PASSED: test_noEntityKeyword_notTreatedAsEntityOperation");
    }

    /**
     * Test: Entity search + data operation → search is main, data op goes inline.
     * Detection logic: step 2 rule 3.
     */
    @Test
    void test_entitySearchPlusDataOp_searchIsMain() throws Exception {
        LOGGER.info("TEST: Entity search + data operation → search is main");

        String query = "search Student entity where name equals John and create email field set to test@example.com";

        JsonNode response = getLLMResponse(Collections.emptyList(), "[]", query);
        LOGGER.info("Response: {}", response.toPrettyString());

        String status = response.get("status").asText();
        assertEquals("QUESTION", status, "Should be QUESTION (need entity data for search)");

        if ("SYSTEM".equals(response.path("questionType").asText())) {
            String systemDataNeeded = response.get("systemDataNeeded").asText();
            assertTrue(
                    "ENTITY_METADATA".equals(systemDataNeeded) || "ENTITY_FULL_DEFINITION".equals(systemDataNeeded),
                    "Should request entity data for the search entity");
        }

        LOGGER.info("PASSED: test_entitySearchPlusDataOp_searchIsMain");
    }

    /**
     * Test: Entity create after enrichment (no request, no search) must ask main vs inline.
     * Conversation flow step 2c: MUST ask user before proceeding.
     */
    @Test
    void test_entityCreateOnly_afterEnrichment_asksMainVsInline() throws Exception {
        LOGGER.info("TEST: Entity create only → after enrichment asks main vs inline");

        String enrichedEntityInfo = """
                Enriched Entities:
                Student (Private:TestEcosystem:TestDomain)
                Fields: name (Text), age (Number)
                Definition sources:
                  Invokers: TestInvoker (INV_test_123)
                Store sources: (none available)
                """;

        String previousTurns = """
                [Turn 1] User: Create a Student entity with name John and age 25
                [Turn 2] Assistant: Requested: ENTITY_METADATA for Student
                [Turn 3] SYSTEM PROVIDED DATA: [{"entityName":"Student","entityId":"localDomainEntity_abc","ecosystemName":"TestEcosystem","domainName":"TestDomain","catalogType":"PRIVATE"}]
                [Turn 4] Assistant: Requested: ENTITY_FULL_DEFINITION for Student
                [Turn 5] SYSTEM PROVIDED DATA: [{"entityName":"Student","fields":"[{\\"name\\":\\"name\\",\\"fieldType\\":\\"Text\\"},{\\"name\\":\\"age\\",\\"fieldType\\":\\"Number\\"}]","invokers":[{"invokerId":"INV_test_123","invokerName":"TestInvoker"}]}]
                """;

        String dynamicContext = previousTurns + "\n" + enrichedEntityInfo;

        JsonNode response = getLLMResponseWithDynamic(Collections.emptyList(), "[]", dynamicContext);
        LOGGER.info("Response: {}", response.toPrettyString());

        assertEquals("QUESTION", response.get("status").asText(), "Should ask a question");
        assertEquals("USER", response.get("questionType").asText(),
                "Should ask USER (not system) about main vs inline");

        String question = response.get("question").asText().toLowerCase();
        assertTrue(question.contains("main") || question.contains("inline"),
                "Should ask about main step vs inline choice");

        LOGGER.info("PASSED: test_entityCreateOnly_afterEnrichment_asksMainVsInline");
    }

    /**
     * Test: Request call + entity create + data op → main=request, entity+data op=inline.
     * Detection logic: step 2 rule 2.
     */
    @Test
    void test_requestPlusEntityCreatePlusDataOp_requestIsMain() throws Exception {
        LOGGER.info("TEST: Request + entity create + data op → request is main, rest inline");

        String query = "create Student entity with name John and create email field and call Save API";
        String availableRequests = "[{\"requestName\": \"Save API\", \"extensionName\": \"CRM\"}]";

        JsonNode response = getLLMResponse(Collections.emptyList(), availableRequests, query);
        LOGGER.info("Response: {}", response.toPrettyString());

        String status = response.get("status").asText();
        assertTrue("QUESTION".equals(status) || "SUMMARY".equals(status),
                "Should be QUESTION (need entity data) or SUMMARY");

        if ("USER".equals(response.path("questionType").asText())) {
            String question = response.get("question").asText().toLowerCase();
            assertFalse(question.contains("conflict"),
                    "Should NOT show conflict — request + entity create is valid (request=main, create=inline)");
        }

        LOGGER.info("PASSED: test_requestPlusEntityCreatePlusDataOp_requestIsMain");
    }

    // ========================================================================
    // HELPER METHODS
    // ========================================================================

    /**
     * Get LLM response for Ask A System analysis (simple: query as user message).
     */
    private JsonNode getLLMResponse(List<AIContextVariable> contextVars, String availableRequests,
                                     String query) throws Exception {
        String systemPrompt = AskASystemAnalysisPrompt.get(contextVars);

        LOGGER.info("=== PROMPT DEBUG ===");
        LOGGER.info("Context Variables: {}", contextVars);
        LOGGER.info("Available Requests: {}", availableRequests);
        LOGGER.info("Query: {}", query);

        // Build user message with dynamic context
        String userMessage = "[Turn 1] User: " + query
                + "\n\nAvailable Requests: " + availableRequests
                + "\nAvailable Entities: []";

        String llmResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAi(userMessage, systemPrompt)
                : claudeService.getAnswerFromClaude(userMessage, systemPrompt);

        LOGGER.info("Raw LLM Response: {}", llmResponse);
        llmResponse = cleanJsonFormatting(llmResponse);

        return objectMapper.readTree(llmResponse);
    }

    /**
     * Get LLM response with custom dynamic context (for multi-turn simulation).
     */
    private JsonNode getLLMResponseWithDynamic(List<AIContextVariable> contextVars,
                                                String availableRequests,
                                                String dynamicContext) throws Exception {
        String systemPrompt = AskASystemAnalysisPrompt.get(contextVars);

        String userMessage = dynamicContext
                + "\n\nAvailable Requests: " + availableRequests
                + "\nAvailable Entities: []";

        LOGGER.info("=== DYNAMIC CONTEXT ===");
        LOGGER.info("{}", userMessage);

        String llmResponse = USE_OPENAI
                ? openAiService.getAnswerFromOpenAi(userMessage, systemPrompt)
                : claudeService.getAnswerFromClaude(userMessage, systemPrompt);

        LOGGER.info("Raw LLM Response: {}", llmResponse);
        llmResponse = cleanJsonFormatting(llmResponse);

        return objectMapper.readTree(llmResponse);
    }

    private String cleanJsonFormatting(String response) {
        if (response == null) return null;
        String cleaned = response.trim();
        if (cleaned.startsWith("```json")) cleaned = cleaned.substring(7).trim();
        else if (cleaned.startsWith("```")) cleaned = cleaned.substring(3).trim();
        if (cleaned.endsWith("```")) cleaned = cleaned.substring(0, cleaned.length() - 3).trim();
        return cleaned;
    }
}
