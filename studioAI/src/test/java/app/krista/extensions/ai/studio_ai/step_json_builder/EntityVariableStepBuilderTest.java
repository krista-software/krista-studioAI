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

package app.krista.extensions.ai.studio_ai.step_json_builder;

import app.krista.extensions.ai.studio_ai.config.TestConfiguration;
import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.service.ClaudeService;
import app.krista.extensions.ai.studio_ai.service.OpenAiService;
import app.krista.extensions.ai.studio_ai.service.PromptProviderFactory;
import app.krista.extensions.ai.studio_ai.prompts.PromptBuilder;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

import static app.krista.extensions.ai.studio_ai.constants.StepType.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * End-to-end tests for Entity support across different step types.
 * 
 * <p>Tests verify that LLM prompts correctly generate JSON structures for Entity scenarios:</p>
 * <ul>
 *   <li>CST_1010 (Person Makes A Request) - Entity variable creation</li>
 *   <li>CST_1040 (Ask A Person) - Entity variable creation</li>
 *   <li>CST_1100 (Loop) - Looping over Entity Lists and Entity subfield Lists</li>
 *   <li>CST_1020 (Make A Decision) - Decisions based on Entity subfields</li>
 * </ul>
 * 
 * <p>NOTE: These tests are DISABLED by default - they make actual LLM API calls.</p>
 */
@Disabled("Tests make actual LLM API calls - run manually")
class EntityVariableStepBuilderTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(EntityVariableStepBuilderTest.class);
    private static final TestConfiguration config = TestConfiguration.getInstance();
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    // Configure which LLM to use: true for OpenAI, false for Claude
    private static final boolean USE_OPENAI = true;

    private OpenAiService openAiService;
    private ClaudeService claudeService;

    @BeforeEach
    void setUp() {
        if (USE_OPENAI) {
            String apiKey = config.getOpenAiApiKey();
            if (apiKey == null || apiKey.trim().isEmpty()) {
                throw new IllegalStateException("OpenAI API key not configured in test.properties");
            }
            openAiService = new OpenAiService(apiKey);
            LOGGER.info("Using OpenAI for tests");
        } else {
            String apiKey = config.getClaudeApiKey();
            if (apiKey == null || apiKey.trim().isEmpty()) {
                throw new IllegalStateException("Claude API key not configured in test.properties");
            }
            claudeService = new ClaudeService(apiKey);
            LOGGER.info("Using Claude for tests");
        }
    }

    // ==================== HELPER METHODS ====================

    /**
     * Gets LLM response for a given prompt.
     */
    private String getLLMResponse(String prompt) {
        if (USE_OPENAI) {
            return openAiService.getAnswerFromOpenAi(prompt, null);
        } else {
            return claudeService.getAnswerFromClaude(prompt, null, null, null, null);
        }
    }

    /**
     * Builds prompt for a given step type and returns LLM response.
     */
    private String getStepResponse(String stepType, String query, List<AIContextVariable> contextVariables, 
                                   Map<String, Object> optionsSettings) {
        PromptBuilder promptBuilder = PromptProviderFactory.get(stepType, contextVariables, optionsSettings, query);
        assertNotNull(promptBuilder, "PromptBuilder should not be null for step type: " + stepType);
        String prompt = promptBuilder.build();
        LOGGER.info("Generated prompt for {}: {}", stepType, prompt);
        
        String response = getLLMResponse(prompt);
        LOGGER.info("LLM response: {}", response);
        return response;
    }

    /**
     * Creates optionsSettings with Student entity metadata (catalog entity).
     */
    private Map<String, Object> createOptionsSettingsWithStudentEntity() {
        Map<String, Object> optionsSettings = new HashMap<>();

        // Domain reference
        Map<String, Object> domainReference = new HashMap<>();
        domainReference.put("ecosystemName", "Ecosystem1");
        domainReference.put("domainName", "Domain1");
        domainReference.put("ecosystemId", "catEntryEcosystem_21ceccda-9af3-491c-a0c3-eacb09abb6ff");
        domainReference.put("domainId", "catEntryDomain_013b4011-8c13-4bfa-99a8-5065374c8fe8");
        domainReference.put("catalogId", "cat_ws_default_5RqQARxP75SfZJKNFFU1Cg_e_e");

        // Entity definition with subfields
        Map<String, Object> entity = new HashMap<>();
        entity.put("name", "Student");
        entity.put("localId", "localDomainEntity_ba9f9251-f57b-4dcb-b999-d2460ed30d96");

        List<Map<String, Object>> fieldsProperties = new ArrayList<>();
        fieldsProperties.add(createFieldProperty("name", "com.krista.fields.Text"));
        fieldsProperties.add(createFieldProperty("age", "com.krista.fields.Number"));
        fieldsProperties.add(createFieldProperty("isActive", "com.krista.fields.Switch"));
        fieldsProperties.add(createFieldProperty("grade", "com.krista.fields.Text"));
        fieldsProperties.add(createFieldProperty("Courses", "com.krista.fields.List"));
        entity.put("fieldsProperties", fieldsProperties);

        // Wrap into searchResult structure
        Map<String, Object> item = new HashMap<>();
        item.put("domainReference", domainReference);
        item.put("entity", entity);

        Map<String, Object> searchResultEntry = new HashMap<>();
        searchResultEntry.put("item", item);

        List<Map<String, Object>> searchResult = new ArrayList<>();
        searchResult.add(searchResultEntry);

        Map<String, Object> entities = new HashMap<>();
        entities.put("searchResult", searchResult);
        optionsSettings.put("entities", entities);

        // Catalog types mapping
        Map<String, String> catalogTypes = new HashMap<>();
        catalogTypes.put("cat_ws_default_5RqQARxP75SfZJKNFFU1Cg_e_e", "PRIVATE");
        optionsSettings.put("catalogTypes", catalogTypes);

        return optionsSettings;
    }

    private Map<String, Object> createFieldProperty(String fieldName, String fieldType) {
        Map<String, Object> fieldProperty = new HashMap<>();
        fieldProperty.put("fieldName", fieldName);
        Map<String, Object> field = new HashMap<>();
        field.put("fieldType", fieldType);
        fieldProperty.put("field", field);
        return fieldProperty;
    }

    /**
     * Creates a Student Entity context variable with subfields for Loop/Decision tests.
     */
    private AIContextVariable createStudentEntityContextVariable() {
        List<AIContextVariable> subFields = new ArrayList<>();
        subFields.add(new AIContextVariable("name", "Text"));
        subFields.add(new AIContextVariable("age", "Number"));
        subFields.add(new AIContextVariable("isActive", "Switch"));
        subFields.add(new AIContextVariable("grade", "Text"));
        subFields.add(new AIContextVariable("Courses", "List"));

        Map<String, Object> metaData = new HashMap<>();
        Map<String, Object> entityTypeDomain = new HashMap<>();
        entityTypeDomain.put("entityName", "Student");
        entityTypeDomain.put("entityId", "localDomainEntity_ba9f9251-f57b-4dcb-b999-d2460ed30d96");
        metaData.put("entityTypeDomain", entityTypeDomain);

        return new AIContextVariable("Student", "EntityReference", "current", metaData, subFields);
    }

    /**
     * Creates a List of Student entities context variable.
     */
    private AIContextVariable createListOfStudentEntitiesContextVariable() {
        Map<String, Object> metaData = new HashMap<>();
        Map<String, Object> entityTypeDomain = new HashMap<>();
        entityTypeDomain.put("entityName", "Student");
        metaData.put("entityTypeDomain", entityTypeDomain);

        AIContextVariable innerEntity = new AIContextVariable("Student", "EntityReference", "current", metaData, new ArrayList<>());

        return new AIContextVariable("Students", "List", "current", new HashMap<>(), List.of(innerEntity));
    }

    /**
     * Creates roles for Ask A Person tests.
     */
    private Map<String, Object> createRolesOptions() {
        Map<String, Object> options = new HashMap<>();
        Map<String, String> roles = new HashMap<>();
        roles.put("Manager", "Manager");
        roles.put("User", "User");
        options.put("roles", roles);
        return options;
    }

    /**
     * Adds Customer entity to optionsSettings for MultiField tests.
     */
    @SuppressWarnings("unchecked")
    private void addCustomerEntityToOptions(Map<String, Object> options) {
        Map<String, Object> entities = (Map<String, Object>) options.get("entities");
        List<Map<String, Object>> searchResult = (List<Map<String, Object>>) entities.get("searchResult");

        Map<String, Object> domainReference = new HashMap<>();
        domainReference.put("catalogId", "cat_ws_default_5RqQARxP75SfZJKNFFU1Cg_e_e");

        Map<String, Object> entity = new HashMap<>();
        entity.put("name", "Customer");
        entity.put("localId", "localDomainEntity_customer_001");
        entity.put("fieldsProperties", List.of(
                createFieldProperty("customerId", "com.krista.fields.Text"),
                createFieldProperty("email", "com.krista.fields.Text")
        ));

        Map<String, Object> item = new HashMap<>();
        item.put("domainReference", domainReference);
        item.put("entity", entity);

        Map<String, Object> entry = new HashMap<>();
        entry.put("item", item);
        searchResult.add(entry);
    }

    // ==================== CST_1010: PERSON MAKES A REQUEST TESTS ====================

    /**
     * Test: Simple Entity field creation.
     * Expected: {"name": "Student", "dataType": "Entity", "options": {"entityName": "Student"}}
     */
    @Test
    void test_CST1010_SimpleEntity() throws Exception {
        String query = "ask for a Student entity";
        Map<String, Object> options = createOptionsSettingsWithStudentEntity();

        String response = getStepResponse(PERSON_MAKES_A_REQUEST.toString(), query, new ArrayList<>(), options);
        JsonNode json = OBJECT_MAPPER.readTree(response);

        assertNotNull(json.get("variables"), "Response should have 'variables' field");
        assertTrue(json.get("variables").isArray(), "'variables' should be an array");
        assertTrue(json.get("variables").size() > 0, "Should have at least one variable");

        JsonNode firstVar = json.get("variables").get(0);
        assertEquals("Entity", firstVar.get("dataType").asText(), "dataType should be 'Entity'");
        // entityName is inside options for Entity type
        assertNotNull(firstVar.get("options"), "Entity variable should have 'options'");
        assertNotNull(firstVar.get("options").get("entityName"), "Entity options should have 'entityName'");

        LOGGER.info("Test passed: Simple Entity - {}", response);
    }

    /**
     * Test: Entity with additional regular field.
     */
    @Test
    void test_CST1010_EntityWithTextField() throws Exception {
        String query = "ask for a Student entity and a text field called feedback";
        Map<String, Object> options = createOptionsSettingsWithStudentEntity();

        String response = getStepResponse(PERSON_MAKES_A_REQUEST.toString(), query, new ArrayList<>(), options);
        JsonNode json = OBJECT_MAPPER.readTree(response);

        assertTrue(json.get("variables").size() >= 2, "Should have at least 2 variables");

        boolean hasEntity = false;
        boolean hasText = false;
        for (JsonNode var : json.get("variables")) {
            if ("Entity".equals(var.get("dataType").asText())) hasEntity = true;
            if ("Text".equals(var.get("dataType").asText())) hasText = true;
        }
        assertTrue(hasEntity, "Should have Entity variable");
        assertTrue(hasText, "Should have Text variable");

        LOGGER.info("Test passed: Entity + Text - {}", response);
    }

    /**
     * Test: List of Entity field creation.
     */
    @Test
    void test_CST1010_ListOfEntity() throws Exception {
        String query = "ask for a list of Student entities";
        Map<String, Object> options = createOptionsSettingsWithStudentEntity();

        String response = getStepResponse(PERSON_MAKES_A_REQUEST.toString(), query, new ArrayList<>(), options);
        JsonNode json = OBJECT_MAPPER.readTree(response);

        JsonNode firstVar = json.get("variables").get(0);
        assertEquals("List", firstVar.get("dataType").asText(), "dataType should be 'List'");
        assertNotNull(firstVar.get("options"), "List variable should have 'options'");
        assertEquals("Entity", firstVar.get("options").get("dataType").asText(), "Inner type should be 'Entity'");
        assertNotNull(firstVar.get("options").get("entityName"), "Should have entityName in options");

        LOGGER.info("Test passed: List of Entity - {}", response);
    }

    /**
     * Test: MultiField with Entity subfield.
     * Uses explicit "multifield" keyword to ensure LLM creates MultiField structure.
     */
    @Test
    void test_CST1010_MultiFieldWithEntity() throws Exception {
        String query = "ask for a multifield called order info with subfields: order id text and customer entity";
        Map<String, Object> options = createOptionsSettingsWithStudentEntity();
        addCustomerEntityToOptions(options);

        String response = getStepResponse(PERSON_MAKES_A_REQUEST.toString(), query, new ArrayList<>(), options);
        JsonNode json = OBJECT_MAPPER.readTree(response);

        // Find the MultiField variable (may not be first)
        JsonNode multiFieldVar = null;
        for (JsonNode var : json.get("variables")) {
            if ("MultiField".equals(var.get("dataType").asText())) {
                multiFieldVar = var;
                break;
            }
        }
        assertNotNull(multiFieldVar, "Should have a MultiField variable");
        assertNotNull(multiFieldVar.get("options"), "MultiField should have 'options'");
        assertNotNull(multiFieldVar.get("options").get("fields"), "MultiField options should have 'fields'");

        boolean hasEntitySubfield = false;
        for (JsonNode field : multiFieldVar.get("options").get("fields")) {
            if ("Entity".equals(field.get("dataType").asText())) {
                hasEntitySubfield = true;
                assertNotNull(field.get("entityName"), "Entity subfield should have entityName");
            }
        }
        assertTrue(hasEntitySubfield, "MultiField should contain Entity subfield");

        LOGGER.info("Test passed: MultiField with Entity - {}", response);
    }

    /**
     * Test: Mixed - Entity + List of Entity + regular field.
     */
    @Test
    void test_CST1010_MixedEntityTypes() throws Exception {
        String query = "ask for a Student entity, a list of Student entities called Enrollments, and a number called count";
        Map<String, Object> options = createOptionsSettingsWithStudentEntity();

        String response = getStepResponse(PERSON_MAKES_A_REQUEST.toString(), query, new ArrayList<>(), options);
        JsonNode json = OBJECT_MAPPER.readTree(response);

        assertTrue(json.get("variables").size() >= 3, "Should have at least 3 variables");

        boolean hasEntity = false, hasList = false, hasNumber = false;
        for (JsonNode var : json.get("variables")) {
            String dataType = var.get("dataType").asText();
            if ("Entity".equals(dataType)) hasEntity = true;
            if ("List".equals(dataType)) hasList = true;
            if ("Number".equals(dataType)) hasNumber = true;
        }
        assertTrue(hasEntity && hasList && hasNumber, "Should have Entity, List, and Number");

        LOGGER.info("Test passed: Mixed Entity Types - {}", response);
    }

    // ==================== CST_1040: ASK A PERSON TESTS ====================

    /**
     * Test: Simple Entity field in Ask A Person.
     * Expected: {"name": "Student", "dataType": "Entity", "options": {"entityName": "Student"}}
     */
    @Test
    void test_CST1040_SimpleEntity() throws Exception {
        String query = "ask user for a Student entity";
        Map<String, Object> options = createOptionsSettingsWithStudentEntity();
        options.putAll(createRolesOptions());

        String response = getStepResponse(ASK_A_PERSON.toString(), query, new ArrayList<>(), options);
        JsonNode json = OBJECT_MAPPER.readTree(response);

        assertNotNull(json.get("variables"), "Response should have 'variables' field");
        JsonNode firstVar = json.get("variables").get(0);
        assertEquals("Entity", firstVar.get("dataType").asText(), "dataType should be 'Entity'");
        // entityName is inside options for Entity type
        assertNotNull(firstVar.get("options"), "Entity variable should have 'options'");
        assertNotNull(firstVar.get("options").get("entityName"), "Entity options should have 'entityName'");

        LOGGER.info("Test passed: ASK_A_PERSON Simple Entity - {}", response);
    }

    /**
     * Test: List of Entity in Ask A Person.
     */
    @Test
    void test_CST1040_ListOfEntity() throws Exception {
        String query = "ask user for a list of Student entities";
        Map<String, Object> options = createOptionsSettingsWithStudentEntity();
        options.putAll(createRolesOptions());

        String response = getStepResponse(ASK_A_PERSON.toString(), query, new ArrayList<>(), options);
        JsonNode json = OBJECT_MAPPER.readTree(response);

        JsonNode firstVar = json.get("variables").get(0);
        assertEquals("List", firstVar.get("dataType").asText(), "dataType should be 'List'");
        assertEquals("Entity", firstVar.get("options").get("dataType").asText(), "Inner type should be 'Entity'");

        LOGGER.info("Test passed: ASK_A_PERSON List of Entity - {}", response);
    }

    /**
     * Test: MultiField with Entity in Ask A Person.
     * Uses explicit "multifield" keyword to ensure LLM creates MultiField structure.
     */
    @Test
    void test_CST1040_MultiFieldWithEntity() throws Exception {
        String query = "ask user for a multifield called order details with subfields: order id text and customer entity";
        Map<String, Object> options = createOptionsSettingsWithStudentEntity();
        addCustomerEntityToOptions(options);
        options.putAll(createRolesOptions());

        String response = getStepResponse(ASK_A_PERSON.toString(), query, new ArrayList<>(), options);
        JsonNode json = OBJECT_MAPPER.readTree(response);

        // Find the MultiField variable (may not be first)
        JsonNode multiFieldVar = null;
        for (JsonNode var : json.get("variables")) {
            if ("MultiField".equals(var.get("dataType").asText())) {
                multiFieldVar = var;
                break;
            }
        }
        assertNotNull(multiFieldVar, "Should have a MultiField variable");

        boolean hasEntitySubfield = false;
        JsonNode fields = multiFieldVar.get("options").get("fields");
        assertNotNull(fields, "MultiField should have fields in options");
        for (JsonNode field : fields) {
            if ("Entity".equals(field.get("dataType").asText())) {
                hasEntitySubfield = true;
            }
        }
        assertTrue(hasEntitySubfield, "MultiField should contain Entity subfield");

        LOGGER.info("Test passed: ASK_A_PERSON MultiField with Entity - {}", response);
    }

    // ==================== CST_1100: LOOP TESTS ====================

    /**
     * Test: Loop over List of Entity.
     */
    @Test
    void test_CST1100_LoopOverListOfEntity() throws Exception {
        String query = "iterate over Students";
        List<AIContextVariable> contextVariables = List.of(createListOfStudentEntitiesContextVariable());

        String response = getStepResponse(LOOP.toString(), query, contextVariables, new HashMap<>());
        JsonNode json = OBJECT_MAPPER.readTree(response);

        assertNotNull(json.get("listVariable"), "Response should have 'listVariable'");
        assertEquals("Students", json.get("listVariable").asText(), "listVariable should be 'Students'");

        LOGGER.info("Test passed: Loop over List of Entity - {}", response);
    }

    /**
     * Test: Loop over Entity's List subfield.
     */
    @Test
    void test_CST1100_LoopOverEntitySubfieldList() throws Exception {
        String query = "iterate over Student's Courses";
        List<AIContextVariable> contextVariables = List.of(createStudentEntityContextVariable());

        String response = getStepResponse(LOOP.toString(), query, contextVariables, new HashMap<>());
        JsonNode json = OBJECT_MAPPER.readTree(response);

        assertNotNull(json.get("listVariable"), "Response should have 'listVariable'");
        assertEquals("Student.Courses", json.get("listVariable").asText(), "listVariable should be 'Student.Courses'");

        LOGGER.info("Test passed: Loop over Entity subfield List - {}", response);
    }

    /**
     * Test: Condition-based loop with Entity subfield.
     */
    @Test
    void test_CST1100_ConditionLoopWithEntitySubfield() throws Exception {
        String query = "repeat until Student's isActive is false";
        List<AIContextVariable> contextVariables = List.of(createStudentEntityContextVariable());

        String response = getStepResponse(LOOP.toString(), query, contextVariables, new HashMap<>());
        JsonNode json = OBJECT_MAPPER.readTree(response);

        assertNotNull(json.get("condition"), "Response should have 'condition'");
        String condition = json.get("condition").asText();
        assertTrue(condition.toLowerCase().contains("student") || condition.toLowerCase().contains("isactive"),
                "Condition should reference Student or isActive");

        LOGGER.info("Test passed: Condition loop with Entity subfield - {}", response);
    }

    // ==================== CST_1020: MAKE A DECISION TESTS ====================

    /**
     * Test: Decision based on Entity subfield (path-based).
     */
    @Test
    void test_CST1020_DecisionOnEntitySubfield() throws Exception {
        String query = "decide based on Student's grade: A, B, C, F";
        List<AIContextVariable> contextVariables = List.of(createStudentEntityContextVariable());

        String response = getStepResponse(MAKE_A_DECISION.toString(), query, contextVariables, new HashMap<>());
        JsonNode json = OBJECT_MAPPER.readTree(response);

        // Should have paths or condition referencing Student.grade
        boolean hasValidStructure = json.has("paths") || json.has("condition") || json.has("pathVariable");
        assertTrue(hasValidStructure, "Response should have decision structure (paths/condition/pathVariable)");

        LOGGER.info("Test passed: Decision on Entity subfield - {}", response);
    }

    /**
     * Test: Boolean decision on Entity subfield.
     */
    @Test
    void test_CST1020_BooleanDecisionOnEntitySubfield() throws Exception {
        String query = "if Student's isActive is true or false";
        List<AIContextVariable> contextVariables = List.of(createStudentEntityContextVariable());

        String response = getStepResponse(MAKE_A_DECISION.toString(), query, contextVariables, new HashMap<>());
        JsonNode json = OBJECT_MAPPER.readTree(response);

        boolean hasValidStructure = json.has("paths") || json.has("condition") || json.has("pathVariable");
        assertTrue(hasValidStructure, "Response should have decision structure");

        LOGGER.info("Test passed: Boolean decision on Entity subfield - {}", response);
    }

    /**
     * Test: Numeric condition on Entity subfield.
     */
    @Test
    void test_CST1020_NumericConditionOnEntitySubfield() throws Exception {
        String query = "if Student's age is greater than 18";
        List<AIContextVariable> contextVariables = List.of(createStudentEntityContextVariable());

        String response = getStepResponse(MAKE_A_DECISION.toString(), query, contextVariables, new HashMap<>());
        JsonNode json = OBJECT_MAPPER.readTree(response);

        assertNotNull(json.get("condition"), "Response should have 'condition'");
        String condition = json.get("condition").asText();
        assertTrue(condition.contains("18") || condition.toLowerCase().contains("age"),
                "Condition should reference age or 18");

        LOGGER.info("Test passed: Numeric condition on Entity subfield - {}", response);
    }

    /**
     * Test: Data presence check on Entity.
     * Expected: {"pathBasedOnValuePresent": ["Student"], "title": "..."}
     */
    @Test
    void test_CST1020_EntityPresenceCheck() throws Exception {
        String query = "decide based on whether Student is present";
        List<AIContextVariable> contextVariables = List.of(createStudentEntityContextVariable());

        String response = getStepResponse(MAKE_A_DECISION.toString(), query, contextVariables, new HashMap<>());
        JsonNode json = OBJECT_MAPPER.readTree(response);

        // For presence check, expect pathBasedOnValuePresent field
        boolean hasValidStructure = json.has("pathBasedOnValuePresent") || json.has("condition") || json.has("paths");
        assertTrue(hasValidStructure, "Response should have decision structure for presence check");

        LOGGER.info("Test passed: Entity presence check - {}", response);
    }

    // ==================== EDGE CASES ====================

    /**
     * Test: Query without 'entity' keyword should NOT create Entity field.
     * Uses a generic name that doesn't match any entity in optionsSettings.
     */
    @Test
    void test_EdgeCase_NoEntityKeyword() throws Exception {
        // Use "person name" instead of "Student" to avoid entity name matching
        String query = "ask for a person name";
        Map<String, Object> options = createOptionsSettingsWithStudentEntity();

        String response = getStepResponse(PERSON_MAKES_A_REQUEST.toString(), query, new ArrayList<>(), options);
        JsonNode json = OBJECT_MAPPER.readTree(response);

        // Should NOT create Entity field without explicit 'entity' keyword
        boolean hasEntity = false;
        for (JsonNode var : json.get("variables")) {
            if ("Entity".equals(var.get("dataType").asText())) {
                hasEntity = true;
            }
        }
        assertFalse(hasEntity, "Should NOT create Entity field without 'entity' keyword");

        // Should create a regular field type (Text, Person, etc.)
        assertTrue(json.get("variables").size() > 0, "Should have at least one variable");
        String dataType = json.get("variables").get(0).get("dataType").asText();
        LOGGER.info("Created field type: {} (expected non-Entity)", dataType);

        LOGGER.info("Test passed: No Entity keyword - {}", response);
    }
}
