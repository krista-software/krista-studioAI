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

import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.dto.AnalysisResponse;
import app.krista.extensions.ai.studio_ai.dto.MainStepConfig;
import app.krista.extensions.ai.studio_ai.service.AnalysisResponseHandler;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Type;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for AskASystemEntityBuilder.
 * Tests entity create and entity search JSON generation from estimatedConfig.
 * All data is mocked — no LLM calls.
 */
@Disabled
class AskASystemEntityBuilderTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(AskASystemEntityBuilderTest.class);
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final Type MAP_TYPE = new TypeToken<Map<String, Object>>() {}.getType();

    /**
     * Mirrors StepJSONService: serialises MainStepConfig to a Map and unwraps the optional
     * nested "estimatedConfig" entry. Uses an instanceof pattern check so no unchecked cast is needed.
     */
    private static Map<String, Object> extractEstimatedConfig(MainStepConfig mainStep) {

        Map<String, Object> mainStepMap = new Gson().fromJson(new Gson().toJson(mainStep), MAP_TYPE);
        if (mainStepMap.get("estimatedConfig") instanceof Map<?, ?> nested) {
            Map<String, Object> result = new HashMap<>();
            nested.forEach((k, v) -> result.put(String.valueOf(k), v));
            return result;
        }
        return mainStepMap;
    }

    private static final String STEP_JSON = """
            {
              "id": "test-step-id",
              "title": "Test Step",
              "branch": [],
              "nextStepId": null,
              "type": "CST_1050",
              "attributes": {},
              "branchingGroups": {},
              "variables": [],
              "requests": [],
              "translations": {},
              "manageInfoConfig": null
            }
            """;

    private Map<String, Object> optionsSettings;

    @BeforeEach
    void setUp() {
        optionsSettings = createOptionsSettingsWithEventDetailsEntity();
    }

    // ========================================================================
    // ENTITY CREATE TESTS
    // ========================================================================

    @Test
    void entityCreate_invokerEntity_buildsCorrectJSON() throws Exception {
        LOGGER.info("TEST: Entity create with invoker-defined entity");

        Map<String, Object> estimatedConfig = new LinkedHashMap<>();
        estimatedConfig.put("entityName", "Event Details");
        estimatedConfig.put("definitionSourceId", "INV_7643354f-bae5-46c3-aa5b-782ac11f0c2d");
        estimatedConfig.put("definitionSourceType", "invoker");
        estimatedConfig.put("storeInvokerId", null);
        estimatedConfig.put("fields", List.of(
                Map.of("name", "Title", "value", "Team Meeting", "valueType", "Constant"),
                Map.of("name", "Location", "value", "Room A", "valueType", "Constant")
        ));

        String result = AskASystemEntityBuilder.build(
                STEP_JSON, "entityCreate", estimatedConfig, Collections.emptyList(), optionsSettings);

        JsonNode json = OBJECT_MAPPER.readTree(result);
        LOGGER.info("Result: {}", json.toPrettyString());

        // Verify entityRequest exists and request is removed
        JsonNode entityRequest = json.get("attributes").get("entityRequest");
        assertNotNull(entityRequest, "entityRequest should exist");
        assertNull(json.get("attributes").get("request"), "request should be removed");

        // Verify entityRequest structure
        assertEquals("Entity", entityRequest.get("infoType").asText());
        assertEquals("Add", entityRequest.get("operationType").asText());

        // Verify field
        JsonNode field = entityRequest.get("field");
        assertEquals("Response", field.get("name").asText());
        assertEquals("com.krista.fields.EntityReference", field.get("fieldType").asText());

        // Verify attributes
        JsonNode attributes = field.get("attributes");
        assertFalse(attributes.get("invokeAsUser").asBoolean());
        assertTrue(attributes.get("alwaysSynthesizeInTestMode").asBoolean());
        assertEquals("M", attributes.get("visualWidth").asText());

        // Verify entityTypeDomain
        JsonNode entityTypeDomain = attributes.get("entityTypeDomain");
        assertNotNull(entityTypeDomain);
        assertEquals("Event Details", entityTypeDomain.get("entityName").asText());
        assertNotNull(entityTypeDomain.get("entityId"));

        // Verify registry
        JsonNode registry = entityTypeDomain.get("registry");
        assertNotNull(registry);
        assertNotNull(registry.get("ecosystemId"));
        assertNotNull(registry.get("domainId"));
        assertEquals("INV_7643354f-bae5-46c3-aa5b-782ac11f0c2d", registry.get("invokerId").asText());

        // Verify attributes.invokerId = definitionSourceId (no storeInvokerId)
        assertEquals("INV_7643354f-bae5-46c3-aa5b-782ac11f0c2d", attributes.get("invokerId").asText());

        // Verify subFieldValues
        JsonNode subFieldValues = entityRequest.get("subFieldValues");
        assertNotNull(subFieldValues);
        assertNotNull(subFieldValues.get("Title"));
        assertEquals("Team Meeting", subFieldValues.get("Title").get("expression").asText());
        assertEquals("RichText", subFieldValues.get("Title").get("language").asText());
        assertNotNull(subFieldValues.get("Location"));
        assertEquals("Room A", subFieldValues.get("Location").get("expression").asText());

        // Verify extensionInvoker
        assertEquals("INV_7643354f-bae5-46c3-aa5b-782ac11f0c2d",
                json.get("attributes").get("extensionInvoker").asText());

        // Verify title
        assertEquals("Create Event Details", json.get("title").asText());

        LOGGER.info("✓ entityCreate_invokerEntity PASSED");
    }

    @Test
    void entityCreate_catalogEntityWithStoreInvoker_usesStoreInvokerId() throws Exception {
        LOGGER.info("TEST: Entity create with catalog entity + store invoker");

        Map<String, Object> estimatedConfig = new LinkedHashMap<>();
        estimatedConfig.put("entityName", "Event Details");
        estimatedConfig.put("definitionSourceId", "cat_5fa2fc97-4b17-44cf-b98f-aa91a459a091");
        estimatedConfig.put("definitionSourceType", "catalog");
        estimatedConfig.put("storeInvokerId", "INV_store_1234-5678");
        estimatedConfig.put("fields", List.of(
                Map.of("name", "Title", "value", "Meeting", "valueType", "Constant")
        ));

        // Add catalog-defined entity to optionsSettings
        Map<String, Object> catalogOptions = createOptionsSettingsWithCatalogEntity();

        String result = AskASystemEntityBuilder.build(
                STEP_JSON, "entityCreate", estimatedConfig, Collections.emptyList(), catalogOptions);

        JsonNode json = OBJECT_MAPPER.readTree(result);
        LOGGER.info("Result: {}", json.toPrettyString());

        // Verify extensionInvoker uses storeInvokerId
        assertEquals("INV_store_1234-5678",
                json.get("attributes").get("extensionInvoker").asText());

        // Verify attributes.invokerId uses storeInvokerId
        JsonNode attributes = json.get("attributes").get("entityRequest")
                .get("field").get("attributes");
        assertEquals("INV_store_1234-5678", attributes.get("invokerId").asText());

        LOGGER.info("✓ entityCreate_catalogEntityWithStoreInvoker PASSED");
    }

    @Test
    void entityCreate_withVariableField_buildsVariableExpression() throws Exception {
        LOGGER.info("TEST: Entity create with variable field value");

        AIContextVariable contactsVar = new AIContextVariable(
                "Contacts", "Text[]", "current", null, new ArrayList<>());

        Map<String, Object> estimatedConfig = new LinkedHashMap<>();
        estimatedConfig.put("entityName", "Event Details");
        estimatedConfig.put("definitionSourceId", "INV_7643354f-bae5-46c3-aa5b-782ac11f0c2d");
        estimatedConfig.put("definitionSourceType", "invoker");
        estimatedConfig.put("storeInvokerId", null);
        estimatedConfig.put("fields", List.of(
                Map.of("name", "Title", "value", "Team Meeting", "valueType", "Constant"),
                Map.of("name", "Contacts", "value", "Contacts", "valueType", "Variable")
        ));

        String result = AskASystemEntityBuilder.build(
                STEP_JSON, "entityCreate", estimatedConfig, List.of(contactsVar), optionsSettings);

        JsonNode json = OBJECT_MAPPER.readTree(result);
        JsonNode subFieldValues = json.get("attributes").get("entityRequest").get("subFieldValues");

        // Verify constant field
        JsonNode titleField = subFieldValues.get("Title");
        assertEquals("Team Meeting", titleField.get("expression").asText());
        assertEquals("RichText", titleField.get("language").asText());

        // Verify variable field
        JsonNode contactsField = subFieldValues.get("Contacts");
        assertNotNull(contactsField, "Contacts subfield should exist");
        assertEquals("Variable", contactsField.get("language").asText());
        assertTrue(contactsField.get("expression").asText().contains("Contacts"),
                "Variable expression should reference Contacts");

        LOGGER.info("✓ entityCreate_withVariableField PASSED");
    }

    @Test
    void entityCreate_resolvesFieldTypesFromMetadata() throws Exception {
        LOGGER.info("TEST: Entity create resolves field types from enriched metadata");

        Map<String, Object> estimatedConfig = new LinkedHashMap<>();
        estimatedConfig.put("entityName", "Event Details");
        estimatedConfig.put("definitionSourceId", "INV_7643354f-bae5-46c3-aa5b-782ac11f0c2d");
        estimatedConfig.put("definitionSourceType", "invoker");
        estimatedConfig.put("storeInvokerId", null);
        estimatedConfig.put("fields", List.of(
                Map.of("name", "Title", "value", "Meeting", "valueType", "Constant"),
                Map.of("name", "Date From", "value", "1773375840000", "valueType", "Constant")
        ));

        String result = AskASystemEntityBuilder.build(
                STEP_JSON, "entityCreate", estimatedConfig, Collections.emptyList(), optionsSettings);

        JsonNode json = OBJECT_MAPPER.readTree(result);
        JsonNode subFieldValues = json.get("attributes").get("entityRequest").get("subFieldValues");

        // Title: resolved as Text → yieldValue "Text", language "RichText"
        assertEquals("Text", subFieldValues.get("Title").get("yieldValue").asText());

        // Date From: resolved as Date → yieldValue "Long", language "Constant"
        assertEquals("Long", subFieldValues.get("Date From").get("yieldValue").asText());
        assertEquals("Constant", subFieldValues.get("Date From").get("language").asText());

        LOGGER.info("✓ entityCreate_resolvesFieldTypesFromMetadata PASSED");
    }

    @Test
    void entityCreate_emptyEstimatedConfig_returnsOriginalStepJSON() throws Exception {
        LOGGER.info("TEST: Entity create with empty estimatedConfig returns original step JSON");

        String result = AskASystemEntityBuilder.build(
                STEP_JSON, "entityCreate", new HashMap<>(), Collections.emptyList(), optionsSettings);

        assertEquals(STEP_JSON, result, "Should return original step JSON when estimatedConfig is empty");

        LOGGER.info("✓ entityCreate_emptyEstimatedConfig PASSED");
    }

    // ========================================================================
    // ENTITY SEARCH TESTS
    // ========================================================================

    @Test
    void entitySearch_invokerEntity_buildsCorrectJSON() throws Exception {
        LOGGER.info("TEST: Entity search with invoker-defined entity");

        Map<String, Object> estimatedConfig = new LinkedHashMap<>();
        estimatedConfig.put("entityName", "Event Details");
        estimatedConfig.put("definitionSourceId", "INV_7643354f-bae5-46c3-aa5b-782ac11f0c2d");
        estimatedConfig.put("definitionSourceType", "invoker");
        estimatedConfig.put("storeInvokerId", null);
        estimatedConfig.put("filters", List.of(
                Map.of("fieldName", "Title", "operator", "equals", "value", "Team Meeting", "valueType", "Constant")
        ));
        estimatedConfig.put("allowMultipleResults", true);
        estimatedConfig.put("maxNumberOfResults", 10);
        estimatedConfig.put("mustFindAtLeastOneResult", false);
        estimatedConfig.put("selectionSize", "N");
        estimatedConfig.put("allowDefaultSearch", false);

        String result = AskASystemEntityBuilder.build(
                STEP_JSON, "entitySearch", estimatedConfig, Collections.emptyList(), optionsSettings);

        JsonNode json = OBJECT_MAPPER.readTree(result);
        LOGGER.info("Result: {}", json.toPrettyString());

        JsonNode entityRequest = json.get("attributes").get("entityRequest");
        assertNotNull(entityRequest, "entityRequest should exist");
        assertNull(json.get("attributes").get("request"), "request should be removed");

        // Verify entityRequest structure
        assertEquals("Entity", entityRequest.get("infoType").asText());
        assertEquals("Query", entityRequest.get("operationType").asText());

        // Verify field
        JsonNode field = entityRequest.get("field");
        assertEquals("Response", field.get("name").asText());
        assertEquals("com.krista.fields.Entity", field.get("fieldType").asText());

        // Verify search-specific attributes
        JsonNode attributes = field.get("attributes");
        assertEquals("N", attributes.get("selectionSize").asText());
        assertFalse(attributes.get("allowDefaultSearch").asBoolean());
        assertEquals("L", attributes.get("visualWidth").asText());

        // Verify entityTypeDomain
        JsonNode entityTypeDomain = attributes.get("entityTypeDomain");
        assertNotNull(entityTypeDomain);
        assertEquals("Event Details", entityTypeDomain.get("entityName").asText());

        // Verify attributes.invokerId
        assertEquals("INV_7643354f-bae5-46c3-aa5b-782ac11f0c2d", attributes.get("invokerId").asText());

        // Verify filters
        JsonNode filters = entityRequest.get("filters");
        assertNotNull(filters);
        assertEquals(1, filters.size());
        assertEquals("Title", filters.get(0).get("fieldName").asText());
        assertEquals("equals", filters.get(0).get("operator").asText());
        // Filter value is now an expression object
        JsonNode filterValue = filters.get(0).get("value");
        assertNotNull(filterValue, "Filter value should be an expression object");
        assertEquals("Team Meeting", filterValue.get("expression").asText());
        assertEquals("Text", filterValue.get("yieldValue").asText());
        assertEquals("RichText", filterValue.get("language").asText());

        // Verify search options
        assertTrue(entityRequest.get("allowMultipleResults").asBoolean());
        assertEquals(10, entityRequest.get("maxNumberOfResults").asInt());
        assertFalse(entityRequest.get("mustFindAtLeastOneResult").asBoolean());

        // Verify empty subFieldValues
        assertTrue(entityRequest.get("subFieldValues").isEmpty());

        // Verify clauses
        assertTrue(entityRequest.get("clauses").isEmpty());

        // Verify extensionInvoker
        assertEquals("INV_7643354f-bae5-46c3-aa5b-782ac11f0c2d",
                json.get("attributes").get("extensionInvoker").asText());

        // Verify title
        assertEquals("Search Event Details", json.get("title").asText());

        LOGGER.info("✓ entitySearch_invokerEntity PASSED");
    }

    @Test
    void entitySearch_withStoreInvoker_usesStoreInvokerId() throws Exception {
        LOGGER.info("TEST: Entity search with store invoker");

        Map<String, Object> estimatedConfig = new LinkedHashMap<>();
        estimatedConfig.put("entityName", "Event Details");
        estimatedConfig.put("definitionSourceId", "cat_5fa2fc97-4b17-44cf-b98f-aa91a459a091");
        estimatedConfig.put("definitionSourceType", "catalog");
        estimatedConfig.put("storeInvokerId", "INV_store_abcd-efgh");
        estimatedConfig.put("filters", List.of(
                Map.of("fieldName", "Title", "operator", "contains", "value", "Meeting", "valueType", "Constant")
        ));

        Map<String, Object> catalogOptions = createOptionsSettingsWithCatalogEntity();

        String result = AskASystemEntityBuilder.build(
                STEP_JSON, "entitySearch", estimatedConfig, Collections.emptyList(), catalogOptions);

        JsonNode json = OBJECT_MAPPER.readTree(result);
        LOGGER.info("Result: {}", json.toPrettyString());

        // Verify extensionInvoker uses storeInvokerId
        assertEquals("INV_store_abcd-efgh",
                json.get("attributes").get("extensionInvoker").asText());

        // Verify attributes.invokerId uses storeInvokerId
        JsonNode attributes = json.get("attributes").get("entityRequest")
                .get("field").get("attributes");
        assertEquals("INV_store_abcd-efgh", attributes.get("invokerId").asText());

        LOGGER.info("✓ entitySearch_withStoreInvoker PASSED");
    }

    @Test
    void entitySearch_noFilters_buildsEmptyFilters() throws Exception {
        LOGGER.info("TEST: Entity search with no filters");

        Map<String, Object> estimatedConfig = new LinkedHashMap<>();
        estimatedConfig.put("entityName", "Event Details");
        estimatedConfig.put("definitionSourceId", "INV_7643354f-bae5-46c3-aa5b-782ac11f0c2d");
        estimatedConfig.put("definitionSourceType", "invoker");
        estimatedConfig.put("storeInvokerId", null);

        String result = AskASystemEntityBuilder.build(
                STEP_JSON, "entitySearch", estimatedConfig, Collections.emptyList(), optionsSettings);

        JsonNode json = OBJECT_MAPPER.readTree(result);
        JsonNode filters = json.get("attributes").get("entityRequest").get("filters");
        assertNotNull(filters);
        assertEquals(0, filters.size());

        LOGGER.info("✓ entitySearch_noFilters PASSED");
    }

    @Test
    void entitySearch_defaultSearchOptions_appliedWhenMissing() throws Exception {
        LOGGER.info("TEST: Entity search uses defaults when search options not in estimatedConfig");

        Map<String, Object> estimatedConfig = new LinkedHashMap<>();
        estimatedConfig.put("entityName", "Event Details");
        estimatedConfig.put("definitionSourceId", "INV_7643354f-bae5-46c3-aa5b-782ac11f0c2d");
        estimatedConfig.put("definitionSourceType", "invoker");
        estimatedConfig.put("storeInvokerId", null);
        estimatedConfig.put("filters", List.of(
                Map.of("fieldName", "Title", "operator", "equals")
        ));
        // Intentionally NOT setting search options — builder should use defaults

        String result = AskASystemEntityBuilder.build(
                STEP_JSON, "entitySearch", estimatedConfig, Collections.emptyList(), optionsSettings);

        JsonNode json = OBJECT_MAPPER.readTree(result);
        JsonNode entityRequest = json.get("attributes").get("entityRequest");

        // Verify defaults
        assertTrue(entityRequest.get("allowMultipleResults").asBoolean(), "Default allowMultipleResults should be true");
        assertEquals(10, entityRequest.get("maxNumberOfResults").asInt(), "Default maxNumberOfResults should be 10");
        assertFalse(entityRequest.get("mustFindAtLeastOneResult").asBoolean(), "Default mustFindAtLeastOneResult should be false");

        JsonNode attributes = entityRequest.get("field").get("attributes");
        assertEquals("N", attributes.get("selectionSize").asText(), "Default selectionSize should be N");
        assertFalse(attributes.get("allowDefaultSearch").asBoolean(), "Default allowDefaultSearch should be false");

        LOGGER.info("✓ entitySearch_defaultSearchOptions PASSED");
    }

    @Test
    void entitySearch_variableFilter_buildsVariableExpression() throws Exception {
        LOGGER.info("TEST: Entity search with variable filter value");

        AIContextVariable titleVar = new AIContextVariable(
                "searchTitle", "Text", "current", null, new ArrayList<>());

        Map<String, Object> estimatedConfig = new LinkedHashMap<>();
        estimatedConfig.put("entityName", "Event Details");
        estimatedConfig.put("definitionSourceId", "INV_7643354f-bae5-46c3-aa5b-782ac11f0c2d");
        estimatedConfig.put("definitionSourceType", "invoker");
        estimatedConfig.put("storeInvokerId", null);
        estimatedConfig.put("filters", List.of(
                Map.of("fieldName", "Title", "operator", "equals", "value", "searchTitle", "valueType", "Variable")
        ));

        String result = AskASystemEntityBuilder.build(
                STEP_JSON, "entitySearch", estimatedConfig, List.of(titleVar), optionsSettings);

        JsonNode json = OBJECT_MAPPER.readTree(result);
        JsonNode filters = json.get("attributes").get("entityRequest").get("filters");

        assertEquals(1, filters.size());
        JsonNode filter = filters.get(0);
        assertEquals("Title", filter.get("fieldName").asText());
        assertEquals("equals", filter.get("operator").asText());
        // Filter value is now an expression object
        JsonNode varFilterValue = filter.get("value");
        assertNotNull(varFilterValue, "Filter value should be an expression object");
        assertEquals("Variable", varFilterValue.get("language").asText());
        assertTrue(varFilterValue.get("expression").asText().contains("searchTitle"),
                "Variable filter expression should reference searchTitle");

        LOGGER.info("✓ entitySearch_variableFilter PASSED");
    }

    // ========================================================================
    // EDGE CASE TESTS
    // ========================================================================

    @Test
    void entityCreate_entityNotInMetadata_usesFallback() throws Exception {
        LOGGER.info("TEST: Entity create when entity not found in metadata — uses fallback");

        Map<String, Object> estimatedConfig = new LinkedHashMap<>();
        estimatedConfig.put("entityName", "NonExistentEntity");
        estimatedConfig.put("definitionSourceId", "INV_unknown");
        estimatedConfig.put("definitionSourceType", "invoker");
        estimatedConfig.put("storeInvokerId", null);
        estimatedConfig.put("fields", List.of(
                Map.of("name", "Field1", "value", "val1", "valueType", "Constant")
        ));

        String result = AskASystemEntityBuilder.build(
                STEP_JSON, "entityCreate", estimatedConfig, Collections.emptyList(), optionsSettings);

        JsonNode json = OBJECT_MAPPER.readTree(result);
        JsonNode entityTypeDomain = json.get("attributes").get("entityRequest")
                .get("field").get("attributes").get("entityTypeDomain");

        // Fallback: entityId is null or absent, entityName from estimatedConfig
        JsonNode entityIdNode = entityTypeDomain.get("entityId");
        assertTrue(entityIdNode == null || entityIdNode.isNull(), "entityId should be null in fallback");
        assertEquals("NonExistentEntity", entityTypeDomain.get("entityName").asText());

        // Fallback registry should have invokerId
        JsonNode registry = entityTypeDomain.get("registry");
        assertEquals("INV_unknown", registry.get("invokerId").asText());

        // Field types should default to Text
        JsonNode subFieldValues = json.get("attributes").get("entityRequest").get("subFieldValues");
        assertEquals("Text", subFieldValues.get("Field1").get("yieldValue").asText());

        LOGGER.info("✓ entityCreate_entityNotInMetadata PASSED");
    }

    @Test
    void entityCreate_catalogEntityNoStoreInvoker_resolvesFromMetadataJson() throws Exception {
        LOGGER.info("TEST: Catalog entity without storeInvokerId — resolves invoker from metadata JSON");

        Map<String, Object> estimatedConfig = new LinkedHashMap<>();
        estimatedConfig.put("entityName", "Event Details");
        estimatedConfig.put("definitionSourceId", "cat_5fa2fc97-4b17-44cf-b98f-aa91a459a091");
        estimatedConfig.put("definitionSourceType", "catalog");
        estimatedConfig.put("storeInvokerId", null);
        estimatedConfig.put("fields", List.of(
                Map.of("name", "Title", "value", "Test", "valueType", "Constant")
        ));

        Map<String, Object> catalogOptions = createOptionsSettingsWithCatalogEntity();

        String result = AskASystemEntityBuilder.build(
                STEP_JSON, "entityCreate", estimatedConfig, Collections.emptyList(), catalogOptions);

        JsonNode json = OBJECT_MAPPER.readTree(result);
        LOGGER.info("Result: {}", json.toPrettyString());

        // extensionInvoker SHOULD be set — resolved from metadata JSON store source
        assertEquals("INV_store_1234-5678",
                json.get("attributes").get("extensionInvoker").asText(),
                "extensionInvoker should be resolved from metadata JSON store source");

        // attributes.invokerId SHOULD be set — same resolution
        JsonNode attributes = json.get("attributes").get("entityRequest")
                .get("field").get("attributes");
        assertEquals("INV_store_1234-5678", attributes.get("invokerId").asText(),
                "attributes.invokerId should be resolved from metadata JSON store source");

        // registry should have invokerId and NOT have catalogId (avoid conflict)
        JsonNode registry = attributes.get("entityTypeDomain").get("registry");
        assertEquals("INV_store_1234-5678", registry.get("invokerId").asText(),
                "registry.invokerId should be resolved from metadata JSON");
        assertNull(registry.get("catalogId"),
                "registry must NOT have catalogId when invokerId is present");

        LOGGER.info("✓ entityCreate_catalogEntityNoStoreInvoker_resolvesFromMetadataJson PASSED");
    }

    @Test
    void entityCreate_nullEstimatedConfig_returnsOriginalJSON() throws Exception {
        LOGGER.info("TEST: Null estimatedConfig returns original step JSON");

        String result = AskASystemEntityBuilder.build(
                STEP_JSON, "entityCreate", null, Collections.emptyList(), optionsSettings);

        assertEquals(STEP_JSON, result);

        LOGGER.info("✓ entityCreate_nullEstimatedConfig PASSED");
    }

    // ========================================================================
    // ENTITY SEARCH — ORDER BY TESTS
    // ========================================================================

    @Test
    void entitySearch_withOrderBy_buildsClauses() throws Exception {
        LOGGER.info("TEST: Entity search with orderBy builds clauses");

        Map<String, Object> estimatedConfig = new LinkedHashMap<>();
        estimatedConfig.put("entityName", "Event Details");
        estimatedConfig.put("definitionSourceId", "INV_7643354f-bae5-46c3-aa5b-782ac11f0c2d");
        estimatedConfig.put("definitionSourceType", "invoker");
        estimatedConfig.put("storeInvokerId", null);
        estimatedConfig.put("filters", List.of(
                Map.of("fieldName", "Title", "operator", "equals", "value", "Meeting", "valueType", "Constant")
        ));
        estimatedConfig.put("orderBy", List.of(
                Map.of("fieldName", "Title", "direction", "ASC")
        ));

        String result = AskASystemEntityBuilder.build(
                STEP_JSON, "entitySearch", estimatedConfig, Collections.emptyList(), optionsSettings);

        JsonNode json = OBJECT_MAPPER.readTree(result);
        LOGGER.info("Result: {}", json.toPrettyString());

        JsonNode clauses = json.get("attributes").get("entityRequest").get("clauses");
        assertNotNull(clauses, "clauses should exist");
        assertEquals(1, clauses.size(), "Should have 1 orderBy clause");

        JsonNode clause = clauses.get(0);
        assertEquals("Title", clause.get("fieldName").asText());
        assertEquals("orderby", clause.get("operator").asText());

        JsonNode clauseValue = clause.get("value");
        assertNotNull(clauseValue, "Clause value should be an expression object");
        assertTrue(clauseValue.get("expression").asText().contains("ASC"),
                "Expression should contain ASC direction");
        assertEquals("Constant", clauseValue.get("language").asText());

        LOGGER.info("PASSED: entitySearch_withOrderBy_buildsClauses");
    }

    @Test
    void entitySearch_multipleOrderBy_buildsAllClauses() throws Exception {
        LOGGER.info("TEST: Entity search with multiple orderBy builds all clauses");

        Map<String, Object> estimatedConfig = new LinkedHashMap<>();
        estimatedConfig.put("entityName", "Event Details");
        estimatedConfig.put("definitionSourceId", "INV_7643354f-bae5-46c3-aa5b-782ac11f0c2d");
        estimatedConfig.put("definitionSourceType", "invoker");
        estimatedConfig.put("storeInvokerId", null);
        estimatedConfig.put("filters", List.of());
        estimatedConfig.put("orderBy", List.of(
                Map.of("fieldName", "Title", "direction", "ASC"),
                Map.of("fieldName", "Date From", "direction", "DESC")
        ));

        String result = AskASystemEntityBuilder.build(
                STEP_JSON, "entitySearch", estimatedConfig, Collections.emptyList(), optionsSettings);

        JsonNode json = OBJECT_MAPPER.readTree(result);

        JsonNode clauses = json.get("attributes").get("entityRequest").get("clauses");
        assertEquals(2, clauses.size(), "Should have 2 orderBy clauses");

        assertEquals("Title", clauses.get(0).get("fieldName").asText());
        assertTrue(clauses.get(0).get("value").get("expression").asText().contains("ASC"));

        assertEquals("Date From", clauses.get(1).get("fieldName").asText());
        assertTrue(clauses.get(1).get("value").get("expression").asText().contains("DESC"));

        LOGGER.info("PASSED: entitySearch_multipleOrderBy_buildsAllClauses");
    }

    // ========================================================================
    // ENTITY SEARCH — MULTIPLE FILTER TESTS
    // ========================================================================

    @Test
    void entitySearch_multipleFilters_mixedTypes_buildsCorrectly() throws Exception {
        LOGGER.info("TEST: Entity search with multiple filters (constant + variable)");

        AIContextVariable nameVar = new AIContextVariable(
                "searchName", "Text", "current", null, new ArrayList<>());

        Map<String, Object> estimatedConfig = new LinkedHashMap<>();
        estimatedConfig.put("entityName", "Event Details");
        estimatedConfig.put("definitionSourceId", "INV_7643354f-bae5-46c3-aa5b-782ac11f0c2d");
        estimatedConfig.put("definitionSourceType", "invoker");
        estimatedConfig.put("storeInvokerId", null);
        estimatedConfig.put("filters", List.of(
                Map.of("fieldName", "Title", "operator", "equals", "value", "Meeting", "valueType", "Constant"),
                Map.of("fieldName", "Location", "operator", "contains", "value", "searchName", "valueType", "Variable")
        ));

        String result = AskASystemEntityBuilder.build(
                STEP_JSON, "entitySearch", estimatedConfig, List.of(nameVar), optionsSettings);

        JsonNode json = OBJECT_MAPPER.readTree(result);

        JsonNode filters = json.get("attributes").get("entityRequest").get("filters");
        assertEquals(2, filters.size(), "Should have 2 filters");

        // First filter: constant
        JsonNode filter1 = filters.get(0);
        assertEquals("Title", filter1.get("fieldName").asText());
        assertEquals("equals", filter1.get("operator").asText());
        assertEquals("RichText", filter1.get("value").get("language").asText());
        assertEquals("Meeting", filter1.get("value").get("expression").asText());

        // Second filter: variable
        JsonNode filter2 = filters.get(1);
        assertEquals("Location", filter2.get("fieldName").asText());
        assertEquals("contains", filter2.get("operator").asText());
        assertEquals("Variable", filter2.get("value").get("language").asText());
        assertTrue(filter2.get("value").get("expression").asText().contains("searchName"));

        LOGGER.info("PASSED: entitySearch_multipleFilters_mixedTypes_buildsCorrectly");
    }

    @Test
    void entitySearch_filterWithoutValue_buildsFilterWithNoValue() throws Exception {
        LOGGER.info("TEST: Entity search filter without value (user skipped)");

        Map<String, Object> estimatedConfig = new LinkedHashMap<>();
        estimatedConfig.put("entityName", "Event Details");
        estimatedConfig.put("definitionSourceId", "INV_7643354f-bae5-46c3-aa5b-782ac11f0c2d");
        estimatedConfig.put("definitionSourceType", "invoker");
        estimatedConfig.put("storeInvokerId", null);
        estimatedConfig.put("filters", List.of(
                Map.of("fieldName", "Title", "operator", "equals")
        ));

        String result = AskASystemEntityBuilder.build(
                STEP_JSON, "entitySearch", estimatedConfig, Collections.emptyList(), optionsSettings);

        JsonNode json = OBJECT_MAPPER.readTree(result);

        JsonNode filters = json.get("attributes").get("entityRequest").get("filters");
        assertEquals(1, filters.size());

        JsonNode filter = filters.get(0);
        assertEquals("Title", filter.get("fieldName").asText());
        assertEquals("equals", filter.get("operator").asText());

        LOGGER.info("PASSED: entitySearch_filterWithoutValue_buildsFilterWithNoValue");
    }

    @Test
    void entitySearch_customSearchOptions_appliedCorrectly() throws Exception {
        LOGGER.info("TEST: Entity search with custom search options");

        Map<String, Object> estimatedConfig = new LinkedHashMap<>();
        estimatedConfig.put("entityName", "Event Details");
        estimatedConfig.put("definitionSourceId", "INV_7643354f-bae5-46c3-aa5b-782ac11f0c2d");
        estimatedConfig.put("definitionSourceType", "invoker");
        estimatedConfig.put("storeInvokerId", null);
        estimatedConfig.put("filters", List.of(
                Map.of("fieldName", "Title", "operator", "equals", "value", "Test", "valueType", "Constant")
        ));
        estimatedConfig.put("allowMultipleResults", false);
        estimatedConfig.put("maxNumberOfResults", 1);
        estimatedConfig.put("mustFindAtLeastOneResult", true);
        estimatedConfig.put("selectionSize", "1");
        estimatedConfig.put("allowDefaultSearch", true);

        String result = AskASystemEntityBuilder.build(
                STEP_JSON, "entitySearch", estimatedConfig, Collections.emptyList(), optionsSettings);

        JsonNode json = OBJECT_MAPPER.readTree(result);
        JsonNode entityRequest = json.get("attributes").get("entityRequest");

        assertFalse(entityRequest.get("allowMultipleResults").asBoolean());
        assertEquals(1, entityRequest.get("maxNumberOfResults").asInt());
        assertTrue(entityRequest.get("mustFindAtLeastOneResult").asBoolean());

        JsonNode attributes = entityRequest.get("field").get("attributes");
        assertEquals("1", attributes.get("selectionSize").asText());
        assertTrue(attributes.get("allowDefaultSearch").asBoolean());

        LOGGER.info("PASSED: entitySearch_customSearchOptions_appliedCorrectly");
    }

    // ========================================================================
    // END-TO-END TESTS: CONFIRMED JSON → parse → route → build → verify
    // ========================================================================

    /**
     * E2E: Entity create CONFIRMED JSON (as LLM would output) → AnalysisResponseHandler.parse()
     * → extract operationType + estimatedConfig → AskASystemEntityBuilder.build() → verify final JSON.
     */
    @Test
    void e2e_entityCreate_confirmedToFinalJSON() throws Exception {
        LOGGER.info("E2E TEST: Entity create — CONFIRMED JSON → final step JSON");

        // Simulate exact LLM CONFIRMED output
        String llmConfirmedJson = """
                {
                  "status": "CONFIRMED",
                  "inlineManageInfo": {"needed": false, "query": ""},
                  "mainStep": {
                    "operationType": "entityCreate",
                    "query": "create Event Details entity with Title='Team Meeting', Location='Room A' from Collaboration (INV_7643354f-bae5-46c3-aa5b-782ac11f0c2d)",
                    "estimatedConfig": {
                      "entityName": "Event Details",
                      "definitionSourceId": "INV_7643354f-bae5-46c3-aa5b-782ac11f0c2d",
                      "definitionSourceType": "invoker",
                      "storeInvokerId": null,
                      "fields": [
                        {"name": "Event Id", "value": "EVT-001", "valueType": "Constant"},
                        {"name": "Title", "value": "Team Meeting", "valueType": "Constant"},
                        {"name": "Location", "value": "Room A", "valueType": "Constant"},
                        {"name": "Details", "value": "Weekly sync", "valueType": "Constant"},
                        {"name": "Date From", "value": "1773375840000", "valueType": "Constant"},
                        {"name": "Date To", "value": "1774585440000", "valueType": "Constant"}
                      ]
                    }
                  }
                }
                """;

        // Step 1: Parse through AnalysisResponseHandler (same as runtime)
        AnalysisResponse analysisResponse = AnalysisResponseHandler.parse(llmConfirmedJson);
        assertTrue(AnalysisResponseHandler.isConfirmed(analysisResponse), "Should be CONFIRMED");

        // Step 2: Extract operationType + estimatedConfig (same as StepJSONService)
        MainStepConfig mainStepConfig = analysisResponse.getMainStep();
        assertNotNull(mainStepConfig);
        String operationType = mainStepConfig.getOperationType();
        assertEquals("entityCreate", operationType);

        Map<String, Object> estimatedConfig = extractEstimatedConfig(analysisResponse.getMainStep());
        assertNotNull(estimatedConfig);
        assertEquals("Event Details", estimatedConfig.get("entityName"));

        // Step 3: Route to builder (same as StepJSONService lines 394-398)
        assertTrue("entityCreate".equals(operationType) || "entitySearch".equals(operationType));

        String result = AskASystemEntityBuilder.build(
                STEP_JSON, operationType, estimatedConfig, Collections.emptyList(), optionsSettings);

        // Step 4: Verify final JSON matches target structure from examples.txt
        JsonNode json = OBJECT_MAPPER.readTree(result);
        LOGGER.info("Final JSON: {}", json.toPrettyString());

        // Verify request removed, entityRequest added
        assertNull(json.get("attributes").get("request"));
        JsonNode entityRequest = json.get("attributes").get("entityRequest");
        assertNotNull(entityRequest);

        // Verify entity create structure
        assertEquals("Entity", entityRequest.get("infoType").asText());
        assertEquals("Add", entityRequest.get("operationType").asText());
        assertEquals("com.krista.fields.EntityReference",
                entityRequest.get("field").get("fieldType").asText());

        // Verify entityTypeDomain resolved from optionsSettings (not from estimatedConfig)
        JsonNode entityTypeDomain = entityRequest.get("field").get("attributes").get("entityTypeDomain");
        assertEquals("localDomainEntity_b13aad88-786e-440a-8131-84351124a9cf",
                entityTypeDomain.get("entityId").asText());
        assertEquals("Event Details", entityTypeDomain.get("entityName").asText());

        JsonNode registry = entityTypeDomain.get("registry");
        assertEquals("catEntryEcosystem_84b53163-327b-4b1b-8c96-9334d292f9f5",
                registry.get("ecosystemId").asText());
        assertEquals("catEntryDomain_5fa2fc97-4b17-44cf-b98f-aa91a459a091",
                registry.get("domainId").asText());
        assertEquals("INV_7643354f-bae5-46c3-aa5b-782ac11f0c2d",
                registry.get("invokerId").asText());

        // Verify subFieldValues built from estimatedConfig fields
        JsonNode subFieldValues = entityRequest.get("subFieldValues");
        assertEquals("EVT-001", subFieldValues.get("Event Id").get("expression").asText());
        assertEquals("Team Meeting", subFieldValues.get("Title").get("expression").asText());
        assertEquals("Room A", subFieldValues.get("Location").get("expression").asText());
        assertEquals("Weekly sync", subFieldValues.get("Details").get("expression").asText());
        assertEquals("1773375840000", subFieldValues.get("Date From").get("expression").asText());
        assertEquals("Long", subFieldValues.get("Date From").get("yieldValue").asText());
        assertEquals("Constant", subFieldValues.get("Date From").get("language").asText());

        // Verify extensionInvoker
        assertEquals("INV_7643354f-bae5-46c3-aa5b-782ac11f0c2d",
                json.get("attributes").get("extensionInvoker").asText());

        // Verify title
        assertEquals("Create Event Details", json.get("title").asText());

        LOGGER.info("✓ e2e_entityCreate_confirmedToFinalJSON PASSED");
    }

    /**
     * E2E: Entity search CONFIRMED JSON → parse → route → build → verify final JSON.
     */
    @Test
    void e2e_entitySearch_confirmedToFinalJSON() throws Exception {
        LOGGER.info("E2E TEST: Entity search — CONFIRMED JSON → final step JSON");

        String llmConfirmedJson = """
                {
                  "status": "CONFIRMED",
                  "inlineManageInfo": {"needed": false, "query": ""},
                  "mainStep": {
                    "operationType": "entitySearch",
                    "query": "search Event Details entity where Title equals 'Team Meeting'",
                    "estimatedConfig": {
                      "entityName": "Event Details",
                      "definitionSourceId": "INV_7643354f-bae5-46c3-aa5b-782ac11f0c2d",
                      "definitionSourceType": "invoker",
                      "storeInvokerId": null,
                      "filters": [
                        {"fieldName": "Title", "operator": "equals", "value": "Team Meeting", "valueType": "Constant"}
                      ],
                      "allowMultipleResults": true,
                      "maxNumberOfResults": 10,
                      "mustFindAtLeastOneResult": false,
                      "selectionSize": "N",
                      "allowDefaultSearch": false
                    }
                  }
                }
                """;

        // Step 1: Parse
        AnalysisResponse analysisResponse = AnalysisResponseHandler.parse(llmConfirmedJson);
        assertTrue(AnalysisResponseHandler.isConfirmed(analysisResponse));

        // Step 2: Extract
        MainStepConfig mainStepConfig = analysisResponse.getMainStep();
        String operationType = mainStepConfig.getOperationType();
        assertEquals("entitySearch", operationType);

        Map<String, Object> estimatedConfig = extractEstimatedConfig(analysisResponse.getMainStep());
        assertEquals("Event Details", estimatedConfig.get("entityName"));

        // Step 3: Build
        String result = AskASystemEntityBuilder.build(
                STEP_JSON, operationType, estimatedConfig, Collections.emptyList(), optionsSettings);

        // Step 4: Verify final JSON matches target from examples.txt
        JsonNode json = OBJECT_MAPPER.readTree(result);
        LOGGER.info("Final JSON: {}", json.toPrettyString());

        assertNull(json.get("attributes").get("request"));
        JsonNode entityRequest = json.get("attributes").get("entityRequest");
        assertNotNull(entityRequest);

        // Verify entity search structure
        assertEquals("Entity", entityRequest.get("infoType").asText());
        assertEquals("Query", entityRequest.get("operationType").asText());
        assertEquals("com.krista.fields.Entity",
                entityRequest.get("field").get("fieldType").asText());

        // Verify search-specific attributes
        JsonNode attributes = entityRequest.get("field").get("attributes");
        assertEquals("N", attributes.get("selectionSize").asText());
        assertFalse(attributes.get("allowDefaultSearch").asBoolean());
        assertEquals("L", attributes.get("visualWidth").asText());

        // Verify entityTypeDomain resolved from optionsSettings
        JsonNode entityTypeDomain = attributes.get("entityTypeDomain");
        assertEquals("localDomainEntity_b13aad88-786e-440a-8131-84351124a9cf",
                entityTypeDomain.get("entityId").asText());
        assertEquals("Event Details", entityTypeDomain.get("entityName").asText());

        // Verify filters
        JsonNode filters = entityRequest.get("filters");
        assertEquals(1, filters.size());
        assertEquals("Title", filters.get(0).get("fieldName").asText());
        assertEquals("equals", filters.get(0).get("operator").asText());
        // Filter value is now an expression object
        JsonNode e2eFilterValue = filters.get(0).get("value");
        assertNotNull(e2eFilterValue, "Filter value should be an expression object");
        assertEquals("Team Meeting", e2eFilterValue.get("expression").asText());
        assertEquals("RichText", e2eFilterValue.get("language").asText());

        // Verify search options
        assertTrue(entityRequest.get("allowMultipleResults").asBoolean());
        assertEquals(10, entityRequest.get("maxNumberOfResults").asInt());
        assertFalse(entityRequest.get("mustFindAtLeastOneResult").asBoolean());

        // Verify empty structures
        assertTrue(entityRequest.get("subFieldValues").isEmpty());
        assertTrue(entityRequest.get("clauses").isEmpty());
        assertNotNull(entityRequest.get("parentMap"));

        // Verify extensionInvoker
        assertEquals("INV_7643354f-bae5-46c3-aa5b-782ac11f0c2d",
                json.get("attributes").get("extensionInvoker").asText());

        // Verify title
        assertEquals("Search Event Details", json.get("title").asText());

        LOGGER.info("✓ e2e_entitySearch_confirmedToFinalJSON PASSED");
    }

    /**
     * E2E: Entity create with store invoker — CONFIRMED → parse → build → verify storeInvokerId used.
     */
    @Test
    void e2e_entityCreate_withStoreInvoker_confirmedToFinalJSON() throws Exception {
        LOGGER.info("E2E TEST: Entity create with storeInvokerId — full flow");

        String llmConfirmedJson = """
                {
                  "status": "CONFIRMED",
                  "inlineManageInfo": {"needed": false, "query": ""},
                  "mainStep": {
                    "operationType": "entityCreate",
                    "query": "create Event Details entity with Title='Test' from Global Catalog (cat_5fa2fc97) store to Store (INV_store_1234-5678)",
                    "estimatedConfig": {
                      "entityName": "Event Details",
                      "definitionSourceId": "cat_5fa2fc97-4b17-44cf-b98f-aa91a459a091",
                      "definitionSourceType": "catalog",
                      "storeInvokerId": "INV_store_1234-5678",
                      "fields": [
                        {"name": "Title", "value": "Test", "valueType": "Constant"}
                      ]
                    }
                  }
                }
                """;

        AnalysisResponse analysisResponse = AnalysisResponseHandler.parse(llmConfirmedJson);
        MainStepConfig mainStepConfig = analysisResponse.getMainStep();
        Map<String, Object> estimatedConfig = extractEstimatedConfig(analysisResponse.getMainStep());

        Map<String, Object> catalogOptions = createOptionsSettingsWithCatalogEntity();

        String result = AskASystemEntityBuilder.build(
                STEP_JSON, mainStepConfig.getOperationType(), estimatedConfig,
                Collections.emptyList(), catalogOptions);

        JsonNode json = OBJECT_MAPPER.readTree(result);
        LOGGER.info("Final JSON: {}", json.toPrettyString());

        // Verify storeInvokerId used for extensionInvoker
        assertEquals("INV_store_1234-5678",
                json.get("attributes").get("extensionInvoker").asText());

        // Verify storeInvokerId used for attributes.invokerId
        assertEquals("INV_store_1234-5678",
                json.get("attributes").get("entityRequest").get("field")
                        .get("attributes").get("invokerId").asText());

        LOGGER.info("✓ e2e_entityCreate_withStoreInvoker PASSED");
    }

    /**
     * E2E: Entity search with filters AND orderBy → full CONFIRMED → parse → build → verify.
     * Target structure: examples.txt #3 (entity search with filters and order by).
     */
    @Test
    void e2e_entitySearch_withFiltersAndOrderBy_confirmedToFinalJSON() throws Exception {
        LOGGER.info("E2E TEST: Entity search with filters + orderBy → final step JSON");

        Map<String, Object> studentOptions = createProductionStudentEntityOptions();

        String llmConfirmedJson = """
                {
                  "status": "CONFIRMED",
                  "inlineManageInfo": {"needed": false, "query": ""},
                  "mainStep": {
                    "operationType": "entitySearch",
                    "query": "search Student entity where Name equals 'shivam' and Age equals order by name ASC",
                    "estimatedConfig": {
                      "entityName": "Student",
                      "definitionSourceId": "cat_ws_930c6f18_ea08_4f0e_b9af_7f0f949adbb0_mqmKA1Mt360gasszrBVr6g_e_e",
                      "definitionSourceType": "catalog",
                      "storeInvokerId": null,
                      "filters": [
                        {"fieldName": "Name", "operator": "equals"},
                        {"fieldName": "Age", "operator": "equals"},
                        {"fieldName": "name", "operator": "equals", "value": "shivam", "valueType": "Constant"}
                      ],
                      "orderBy": [
                        {"fieldName": "name", "direction": "ASC"}
                      ],
                      "allowMultipleResults": true,
                      "maxNumberOfResults": 5,
                      "mustFindAtLeastOneResult": false,
                      "selectionSize": "N",
                      "allowDefaultSearch": false
                    }
                  }
                }
                """;

        AnalysisResponse analysisResponse = AnalysisResponseHandler.parse(llmConfirmedJson);
        assertTrue(AnalysisResponseHandler.isConfirmed(analysisResponse));

        MainStepConfig mainStepConfig = analysisResponse.getMainStep();
        assertEquals("entitySearch", mainStepConfig.getOperationType());

        Map<String, Object> estimatedConfig = extractEstimatedConfig(analysisResponse.getMainStep());

        String result = AskASystemEntityBuilder.build(
                STEP_JSON, mainStepConfig.getOperationType(), estimatedConfig,
                Collections.emptyList(), studentOptions);

        JsonNode json = OBJECT_MAPPER.readTree(result);
        LOGGER.info("Final JSON: {}", json.toPrettyString());

        JsonNode entityRequest = json.get("attributes").get("entityRequest");
        assertNotNull(entityRequest);
        assertEquals("Entity", entityRequest.get("infoType").asText());
        assertEquals("Query", entityRequest.get("operationType").asText());
        assertEquals("com.krista.fields.Entity",
                entityRequest.get("field").get("fieldType").asText());

        // Verify filters
        JsonNode filters = entityRequest.get("filters");
        assertNotNull(filters);
        assertEquals(3, filters.size(), "Should have 3 filters");

        // First two filters: no value (user skipped)
        assertEquals("Name", filters.get(0).get("fieldName").asText());
        assertEquals("equals", filters.get(0).get("operator").asText());

        assertEquals("Age", filters.get(1).get("fieldName").asText());
        assertEquals("equals", filters.get(1).get("operator").asText());

        // Third filter: with value
        assertEquals("name", filters.get(2).get("fieldName").asText());
        JsonNode thirdFilterValue = filters.get(2).get("value");
        assertNotNull(thirdFilterValue);
        assertEquals("shivam", thirdFilterValue.get("expression").asText());

        // Verify clauses (orderBy)
        JsonNode clauses = entityRequest.get("clauses");
        assertNotNull(clauses, "clauses should exist for orderBy");
        assertEquals(1, clauses.size(), "Should have 1 orderBy clause");
        assertEquals("name", clauses.get(0).get("fieldName").asText());
        assertEquals("orderby", clauses.get(0).get("operator").asText());
        assertTrue(clauses.get(0).get("value").get("expression").asText().contains("ASC"));

        // Verify search options
        assertTrue(entityRequest.get("allowMultipleResults").asBoolean());
        assertEquals(5, entityRequest.get("maxNumberOfResults").asInt());
        assertFalse(entityRequest.get("mustFindAtLeastOneResult").asBoolean());

        // Verify entityTypeDomain
        JsonNode entityTypeDomain = entityRequest.get("field").get("attributes").get("entityTypeDomain");
        assertEquals("Student", entityTypeDomain.get("entityName").asText());

        // Verify title
        assertEquals("Search Student", json.get("title").asText());

        LOGGER.info("PASSED: e2e_entitySearch_withFiltersAndOrderBy_confirmedToFinalJSON");
    }

    // ========================================================================
    // PRODUCTION SCENARIO TESTS (from real logs)
    // ========================================================================

    /**
     * Reproduces the EXACT production scenario that failed:
     * - Entity: "Student" (catalog-defined, no direct invokers)
     * - Catalog: cat_ws_930c6f18_ea08_4f0e_b9af_7f0f949adbb0_mqmKA1Mt360gasszrBVr6g_e_e
     * - 6 store invokers available in metadata JSON
     * - LLM returns storeInvokerId=null (didn't pick one)
     * - Fields: Name (Text), Age (Number), Roll No (Number)
     *
     * Expected: builder resolves invoker from metadata JSON store sources.
     */
    @Test
    void e2e_productionScenario_catalogEntity_studentCreate() throws Exception {
        LOGGER.info("PRODUCTION REPLAY TEST: Student entity create (catalog, no storeInvokerId)");

        // Exact LLM CONFIRMED output from production (line 409-438 in logs.txt)
        String llmConfirmedJson = """
                {
                  "status": "CONFIRMED",
                  "inlineManageInfo": {"needed": false, "query": ""},
                  "mainStep": {
                    "operationType": "entityCreate",
                    "query": "create Student entity with Name='John' (Constant, Text), Age=25 (Constant, Number) from Shivam (cat_ws_930c6f18_ea08_4f0e_b9af_7f0f949adbb0_mqmKA1Mt360gasszrBVr6g_e_e)",
                    "estimatedConfig": {
                      "entityName": "Student",
                      "entityId": "localDomainEntity_f6294c5f-ae2e-48df-8c66-67fdc315156c",
                      "definitionSourceId": "cat_ws_930c6f18_ea08_4f0e_b9af_7f0f949adbb0_mqmKA1Mt360gasszrBVr6g_e_e",
                      "definitionSourceType": "catalog",
                      "storeInvokerId": null,
                      "ecosystemId": "catEntryEcosystem_ccfda2c9-2e34-4bb3-9ab7-f12cf05538f3",
                      "domainId": "catEntryDomain_bcd1d147-85bc-4b6a-bf67-63be9a38d918",
                      "fieldName": "Response",
                      "fields": [
                        {"name": "Name", "value": "John", "valueType": "Constant"},
                        {"name": "Age", "value": 25, "valueType": "Constant"}
                      ]
                    }
                  }
                }
                """;

        // Exact enriched entity data from production (matching EntityFieldEnricher output)
        Map<String, Object> optionsSettings = createProductionStudentEntityOptions();

        // Parse → extract → build (same as runtime)
        AnalysisResponse analysisResponse = AnalysisResponseHandler.parse(llmConfirmedJson);
        assertTrue(AnalysisResponseHandler.isConfirmed(analysisResponse));

        MainStepConfig mainStepConfig = analysisResponse.getMainStep();
        assertEquals("entityCreate", mainStepConfig.getOperationType());

        Map<String, Object> estimatedConfig = extractEstimatedConfig(analysisResponse.getMainStep());

        String result = AskASystemEntityBuilder.build(
                STEP_JSON, mainStepConfig.getOperationType(), estimatedConfig,
                Collections.emptyList(), optionsSettings);

        JsonNode json = OBJECT_MAPPER.readTree(result);
        LOGGER.info("PRODUCTION REPLAY Result: {}", json.toPrettyString());

        // ---- Verify against examples.txt target structure ----

        // 1. extensionInvoker MUST be set (resolved from metadata store source)
        assertNotNull(json.get("attributes").get("extensionInvoker"),
                "extensionInvoker MUST be set — resolved from metadata JSON store source");
        String resolvedInvokerId = json.get("attributes").get("extensionInvoker").asText();
        assertTrue(resolvedInvokerId.startsWith("INV_"),
                "extensionInvoker should be an INV_ id, got: " + resolvedInvokerId);

        // 2. entityRequest structure
        JsonNode entityRequest = json.get("attributes").get("entityRequest");
        assertNotNull(entityRequest);
        assertEquals("Entity", entityRequest.get("infoType").asText());
        assertEquals("Add", entityRequest.get("operationType").asText());

        // 3. field structure
        JsonNode field = entityRequest.get("field");
        assertEquals("Response", field.get("name").asText());
        assertEquals("com.krista.fields.EntityReference", field.get("fieldType").asText());

        // 4. attributes.invokerId MUST be set
        JsonNode attributes = field.get("attributes");
        assertEquals(resolvedInvokerId, attributes.get("invokerId").asText(),
                "attributes.invokerId must match extensionInvoker");

        // 5. entityTypeDomain
        JsonNode entityTypeDomain = attributes.get("entityTypeDomain");
        assertEquals("Student", entityTypeDomain.get("entityName").asText());
        assertEquals("localDomainEntity_f6294c5f-ae2e-48df-8c66-67fdc315156c",
                entityTypeDomain.get("entityId").asText());

        // 6. registry MUST have invokerId + ecosystemName + domainName, must NOT have catalogId
        JsonNode registry = entityTypeDomain.get("registry");
        assertNotNull(registry.get("invokerId"), "registry must have invokerId");
        assertEquals(resolvedInvokerId, registry.get("invokerId").asText());
        assertNull(registry.get("catalogId"),
                "registry must NOT have catalogId when invokerId is present (avoid conflict)");
        assertNotNull(registry.get("ecosystemId"));
        assertNotNull(registry.get("domainId"));
        assertEquals("Examples", registry.get("ecosystemName").asText());
        assertEquals("Entity Requests", registry.get("domainName").asText());

        // 7. subFieldValues — Age should be "25" not "25.0" (Gson Double fix)
        JsonNode subFieldValues = entityRequest.get("subFieldValues");
        assertEquals("John", subFieldValues.get("Name").get("expression").asText());
        assertEquals("Text", subFieldValues.get("Name").get("yieldValue").asText());
        assertEquals("RichText", subFieldValues.get("Name").get("language").asText());

        assertEquals("25", subFieldValues.get("Age").get("expression").asText(),
                "Age should be '25' not '25.0' — Gson Double conversion must be handled");
        assertEquals("Double", subFieldValues.get("Age").get("yieldValue").asText());
        assertEquals("Constant", subFieldValues.get("Age").get("language").asText());

        // 8. request removed
        assertNull(json.get("attributes").get("request"));

        LOGGER.info("✓ e2e_productionScenario_catalogEntity_studentCreate PASSED");
    }

    // ========================================================================
    // HELPER METHODS
    // ========================================================================

    /**
     * Creates optionsSettings matching EXACT production data for Student entity.
     * From logs: catalog entity, 3 fields, metadata JSON with 8 def sources + 6 store sources.
     */
    private Map<String, Object> createProductionStudentEntityOptions() {
        Map<String, Object> optionsSettings = new HashMap<>();

        List<Map<String, Object>> enrichedEntities = new ArrayList<>();

        Map<String, Object> entity = new HashMap<>();
        entity.put("entityName", "Student");
        entity.put("entityId", "localDomainEntity_f6294c5f-ae2e-48df-8c66-67fdc315156c");
        entity.put("ecosystemName", "Examples");
        entity.put("domainName", "Entity Requests");
        entity.put("ecosystemId", "catEntryEcosystem_ccfda2c9-2e34-4bb3-9ab7-f12cf05538f3");
        entity.put("domainId", "catEntryDomain_bcd1d147-85bc-4b6a-bf67-63be9a38d918");
        entity.put("catalogId", "cat_ws_930c6f18_ea08_4f0e_b9af_7f0f949adbb0_mqmKA1Mt360gasszrBVr6g_e_e");
        entity.put("catalogType", "WORKSPACE");
        // NO direct "invokers" list — catalog entity (EntityFieldEnricher doesn't set it)

        // Metadata JSON — from production logs line 240 (trimmed to 2 store sources for test brevity)
        String metadataJson = """
                {"definitionSources":[{"type":"catalog","info":{"id":"cat_ws_930c6f18_ea08_4f0e_b9af_7f0f949adbb0_mqmKA1Mt360gasszrBVr6g_e_e","name":"Shivam"}},{"type":"invoker","info":{"id":"INV_98e69b00-2d2e-4b0c-8a7a-375d4a203500","name":"Krista Managed Entities (2)"}}],"storeSources":[{"type":"invoker","info":{"id":"INV_98e69b00-2d2e-4b0c-8a7a-375d4a203500","name":"Krista Managed Entities (2)"}},{"type":"invoker","info":{"id":"INV_44ee9af0-9691-4308-8dee-7c0879b96275","name":"Krista Managed Entities"}}]}""";
        entity.put("metadata", metadataJson);

        // Fields from production: Roll No (Number), Age (Number), Name (Text)
        List<Map<String, Object>> fieldsProperties = new ArrayList<>();
        fieldsProperties.add(createFieldProperty("Roll No", "com.krista.fields.Number"));
        fieldsProperties.add(createFieldProperty("Age", "com.krista.fields.Number"));
        fieldsProperties.add(createFieldProperty("Name", "com.krista.fields.Text"));
        entity.put("fieldsProperties", fieldsProperties);

        enrichedEntities.add(entity);

        optionsSettings.put("enrichedEntities", enrichedEntities);
        optionsSettings.put("workspaceEntitiesMetaData", new ArrayList<>(enrichedEntities));

        return optionsSettings;
    }

    /**
     * Creates optionsSettings with enriched Event Details entity (invoker-defined).
     * Mimics the data stored after ENTITY_METADATA → ENTITY_FULL_DEFINITION enrichment.
     */
    private Map<String, Object> createOptionsSettingsWithEventDetailsEntity() {
        Map<String, Object> optionsSettings = new HashMap<>();

        // Enriched entities list (populated by EntityDataMerger.mergeEntityFullDefinition)
        List<Map<String, Object>> enrichedEntities = new ArrayList<>();

        Map<String, Object> entity = new HashMap<>();
        entity.put("entityName", "Event Details");
        entity.put("entityId", "localDomainEntity_b13aad88-786e-440a-8131-84351124a9cf");
        entity.put("ecosystemName", "Essentials");
        entity.put("domainName", "Collaboration");
        entity.put("ecosystemId", "catEntryEcosystem_84b53163-327b-4b1b-8c96-9334d292f9f5");
        entity.put("domainId", "catEntryDomain_5fa2fc97-4b17-44cf-b98f-aa91a459a091");
        entity.put("catalogId", null);
        entity.put("catalogType", "WORKSPACE");

        // Invokers
        List<Map<String, Object>> invokers = new ArrayList<>();
        Map<String, Object> invoker = new HashMap<>();
        invoker.put("invokerId", "INV_7643354f-bae5-46c3-aa5b-782ac11f0c2d");
        invoker.put("invokerName", "Collaboration");
        invoker.put("extensionName", "Collaboration");
        invokers.add(invoker);
        entity.put("invokers", invokers);

        // Fields (enriched with fieldsProperties)
        List<Map<String, Object>> fieldsProperties = new ArrayList<>();

        fieldsProperties.add(createFieldProperty("Event Id", "com.krista.fields.Text"));
        fieldsProperties.add(createFieldProperty("Title", "com.krista.fields.Text"));
        fieldsProperties.add(createFieldProperty("Location", "com.krista.fields.Text"));
        fieldsProperties.add(createFieldProperty("Contacts", "com.krista.fields.Text"));
        fieldsProperties.add(createFieldProperty("Details", "com.krista.fields.Text"));
        fieldsProperties.add(createFieldProperty("Date From", "com.krista.fields.Date"));
        fieldsProperties.add(createFieldProperty("Date To", "com.krista.fields.Date"));

        entity.put("fieldsProperties", fieldsProperties);
        enrichedEntities.add(entity);

        optionsSettings.put("enrichedEntities", enrichedEntities);
        optionsSettings.put("workspaceEntitiesMetaData", new ArrayList<>(enrichedEntities));

        return optionsSettings;
    }

    /**
     * Creates optionsSettings with a catalog-defined entity (for catalog + storeInvoker tests).
     * Matches real-world enrichment: catalog entities have NO direct "invokers" list,
     * but DO have a "metadata" JSON string with definitionSources and storeSources
     * (populated by EntityFieldEnricher from CatalogRequestEntityService metadata).
     */
    private Map<String, Object> createOptionsSettingsWithCatalogEntity() {
        Map<String, Object> optionsSettings = new HashMap<>();

        List<Map<String, Object>> enrichedEntities = new ArrayList<>();

        Map<String, Object> entity = new HashMap<>();
        entity.put("entityName", "Event Details");
        entity.put("entityId", "localDomainEntity_b13aad88-786e-440a-8131-84351124a9cf");
        entity.put("ecosystemName", "Essentials");
        entity.put("domainName", "Collaboration");
        entity.put("ecosystemId", "catEntryEcosystem_84b53163-327b-4b1b-8c96-9334d292f9f5");
        entity.put("domainId", "catEntryDomain_5fa2fc97-4b17-44cf-b98f-aa91a459a091");
        entity.put("catalogId", "cat_5fa2fc97-4b17-44cf-b98f-aa91a459a091");
        entity.put("catalogType", "WORKSPACE");
        // No direct "invokers" list — catalog entities don't have this (EntityFieldEnricher doesn't set it)

        // Metadata JSON string — this is how EntityFieldEnricher stores invoker info for catalog entities
        String metadataJson = """
                {"definitionSources":[{"type":"catalog","info":{"id":"cat_5fa2fc97-4b17-44cf-b98f-aa91a459a091","name":"Collaboration Catalog"}},{"type":"invoker","info":{"id":"INV_store_1234-5678","name":"Collaboration Store"}}],"storeSources":[{"type":"invoker","info":{"id":"INV_store_1234-5678","name":"Collaboration Store"}}]}""";
        entity.put("metadata", metadataJson);

        List<Map<String, Object>> fieldsProperties = new ArrayList<>();
        fieldsProperties.add(createFieldProperty("Title", "com.krista.fields.Text"));
        entity.put("fieldsProperties", fieldsProperties);

        enrichedEntities.add(entity);

        optionsSettings.put("enrichedEntities", enrichedEntities);
        optionsSettings.put("workspaceEntitiesMetaData", new ArrayList<>(enrichedEntities));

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
}
