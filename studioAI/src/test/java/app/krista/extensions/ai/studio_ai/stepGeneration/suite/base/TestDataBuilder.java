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

package app.krista.extensions.ai.studio_ai.stepGeneration.suite.base;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Fluent builders for the inputs to {@code StudioGenerativeAIArea.generateStepJSONJob}.
 *
 * <p>The catalog method takes six string arguments — query, conversationDefinition, stepJSON,
 * stepType, options, previousStepID. Tests assemble those strings via the builders here so the
 * shape stays consistent across hundreds of tests and a regression in any shape surfaces in one
 * place.</p>
 *
 * <p>Three builders are exposed:</p>
 * <ul>
 *   <li>{@link #options()} — programmatic builder for the optionsSettings JSON.</li>
 *   <li>{@link #conversation()} — programmatic builder for the conversationDefinition JSON.</li>
 *   <li>Pre-loaded fixture access via the {@code fixtures} package.</li>
 * </ul>
 *
 * <p>The builders emit canonical key shapes verified against the captured workspace dumps in
 * {@code .augment/step-generation-test-suite/fixtures/optionsSettings_sample_*.json}.</p>
 */
public final class TestDataBuilder {

    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    private TestDataBuilder() {

    }

    /**
     * Returns a new options-builder that produces a {@code Map<String, Object>} compatible with
     * the catalog method's options JSON parameter.
     *
     * @return a fresh options builder
     */
    public static OptionsBuilder options() {

        return new OptionsBuilder();
    }

    /**
     * Returns a new conversation-builder that produces a Krista conversation definition JSON.
     *
     * @return a fresh conversation builder
     */
    public static ConversationBuilder conversation() {

        return new ConversationBuilder();
    }

    /**
     * Serialises an arbitrary value to JSON using the suite's canonical Gson configuration.
     *
     * @param value the value to serialise
     * @return JSON string
     */
    public static String toJson(Object value) {

        return GSON.toJson(value);
    }

    /**
     * Fluent builder for the {@code options} JSON parameter passed to the catalog method.
     *
     * <p>Default content matches the minimal capture shape: env-only ContextVariable,
     * KristaTimeZone {@code Asia/Calcutta}, empty {@code attributeFieldTypes}.</p>
     */
    public static final class OptionsBuilder {

        private final Map<String, Object> root = new LinkedHashMap<>();
        private final List<Map<String, Object>> workspaceEntities = new ArrayList<>();
        private final Map<String, Map<String, Object>> requests = new LinkedHashMap<>();
        private final List<Map<String, Object>> conversations = new ArrayList<>();

        private OptionsBuilder() {

            root.put("attributeFieldTypes", new ArrayList<>());
            root.put("KristaTimeZone", "Asia/Calcutta");
            // workspaceName is injected by the catalog method itself at runtime — do not set it
            // here, otherwise Gson sees a duplicate key.
            // ContextVariable must be a JSON-encoded string of AIContextVariable[] (empty array
            // is fine when no context variables exist) — without this, the handler attempts to
            // build context via ConversationContextExtractor which NPEs on a null steps list.
            root.put("ContextVariable", "[]");
        }

        /**
         * Sets the time zone used for date / datetime defaults.
         *
         * @param zone IANA zone identifier
         * @return this builder
         */
        public OptionsBuilder withTimezone(String zone) {

            root.put("KristaTimeZone", zone);
            return this;
        }

        /**
         * Sets the {@code ContextVariable} JSON string. Pass the env-vars-only string from
         * {@code StepFixtures.envContextVariables()} unless a test needs current-scope variables.
         *
         * @param contextVariableJson the JSON string carrying the AIContextVariable list
         * @return this builder
         */
        public OptionsBuilder withContextVariableJson(String contextVariableJson) {

            root.put("ContextVariable", contextVariableJson);
            return this;
        }

        /**
         * Adds one workspace entity to the {@code workspaceEntitiesMetaData} list. Multiple calls
         * append.
         *
         * @param entity the entity descriptor
         * @return this builder
         */
        public OptionsBuilder withEntity(Map<String, Object> entity) {

            workspaceEntities.add(entity);
            return this;
        }

        /**
         * Adds a synthetic entity by name. Convenience for tests that need an entity in the
         * options without composing a full descriptor — useful when the entity field name is
         * what the test asserts on, not the entity's structure.
         *
         * @param entityName user-visible entity name
         * @return this builder
         */
        public OptionsBuilder withEntityNamed(String entityName) {

            String slug = entityName.replaceAll("[^A-Za-z0-9]", "_").toLowerCase();
            Map<String, Object> entity = new LinkedHashMap<>();
            entity.put("entityName", entityName);
            entity.put("entityId", "localDomainEntity_test_" + slug + "_0001");
            entity.put("ecosystemName", "TestEcosystem");
            entity.put("ecosystemId", "catEntryEcosystem_test_synth_0001");
            entity.put("domainName", "TestDomain");
            entity.put("domainId", "catEntryDomain_test_synth_0001");
            entity.put("catalogId", "cat_test_global_0001");
            entity.put("catalogName", "Krista Global Catalog");
            entity.put("catalogType", "APPLIANCE");
            entity.put("invokers", new ArrayList<>());
            entity.put("isCatalogEntity", true);
            entity.put("fieldsProperties", new ArrayList<>());
            workspaceEntities.add(entity);
            return this;
        }

        /**
         * Adds one catalog request to the {@code requests} map keyed by the request key.
         *
         * @param requestKey   key shape: {@code localDomainRequest_<id>_INV_<invokerId>}
         * @param request      the request descriptor
         * @return this builder
         */
        public OptionsBuilder withRequest(String requestKey, Map<String, Object> request) {

            requests.put(requestKey, request);
            return this;
        }

        /**
         * Adds one pre-loaded conversation summary to the {@code conversations} list.
         *
         * @param conversation the conversation summary descriptor
         * @return this builder
         */
        public OptionsBuilder withConversation(Map<String, Object> conversation) {

            conversations.add(conversation);
            return this;
        }

        /**
         * Convenience: adds a synthetic conversation summary by name. Synthesises the
         * {@code conversationId}, {@code mode=TEST}, and a stable topic for tests that drive
         * real-mode CST_1075 (Call Another Conversation) without hand-building a full descriptor.
         *
         * @param conversationName user-visible conversation name
         * @param channelName      topic / channel display name
         * @return this builder
         */
        public OptionsBuilder withConversationNamed(String conversationName, String channelName) {

            String slug = conversationName.replaceAll("[^A-Za-z0-9]", "_").toLowerCase();
            String channelSlug = channelName.replaceAll("[^A-Za-z0-9]", "_").toLowerCase();
            Map<String, Object> conv = new LinkedHashMap<>();
            conv.put("conversationId", "CD_test_" + slug + "_0001");
            conv.put("conversationName", conversationName);
            conv.put("mode", "TEST");
            conv.put("topicId", "defnMult_test_" + channelSlug + "_0001");
            conv.put("topicName", channelName);
            conversations.add(conv);
            return this;
        }

        /**
         * Convenience: adds a synthetic entity with a populated {@code fieldsProperties} list so
         * real-mode tests have the entity's schema. Field specs are {@code "name:Text"} pairs.
         *
         * @param entityName user-visible entity name
         * @param fieldSpecs each spec is {@code "<fieldName>:<dataType>"} (e.g. {@code "email:Email"})
         * @return this builder
         */
        public OptionsBuilder withEntityNamedAndFields(String entityName, String... fieldSpecs) {

            String slug = entityName.replaceAll("[^A-Za-z0-9]", "_").toLowerCase();
            Map<String, Object> entity = new LinkedHashMap<>();
            entity.put("entityName", entityName);
            entity.put("entityId", "localDomainEntity_test_" + slug + "_0001");
            entity.put("ecosystemName", "TestEcosystem");
            entity.put("ecosystemId", "catEntryEcosystem_test_synth_0001");
            entity.put("domainName", "TestDomain");
            entity.put("domainId", "catEntryDomain_test_synth_0001");
            entity.put("catalogId", "cat_test_global_0001");
            entity.put("catalogName", "Krista Global Catalog");
            entity.put("catalogType", "APPLIANCE");
            entity.put("invokers", new ArrayList<>());
            entity.put("isCatalogEntity", true);
            List<Map<String, Object>> fieldsProperties = new ArrayList<>();
            for (String spec : fieldSpecs) {
                int colon = spec.indexOf(':');
                String fieldName = colon < 0 ? spec : spec.substring(0, colon);
                String dataType = colon < 0 ? "Text" : spec.substring(colon + 1);
                Map<String, Object> fieldDef = new LinkedHashMap<>();
                fieldDef.put("fieldType", "com.krista.fields." + dataType);
                Map<String, Object> field = new LinkedHashMap<>();
                field.put("fieldName", fieldName);
                field.put("field", fieldDef);
                fieldsProperties.add(field);
            }
            entity.put("fieldsProperties", fieldsProperties);
            workspaceEntities.add(entity);
            return this;
        }

        /**
         * Convenience: adds an entity with both field schema AND a store invoker. Required for
         * entity-CREATE tests where the production LLM needs to know which extension/invoker
         * handles persistence — without an invoker, the LLM keeps asking "where should I save
         * this?" and the conversation never converges.
         *
         * @param entityName    user-visible entity name
         * @param extensionName extension that handles storage (e.g. {@code "NetSuite"})
         * @param invokerId     invoker id (e.g. {@code "INV_test_netsuite_0001"})
         * @param fieldSpecs    each spec is {@code "<fieldName>:<dataType>"}
         * @return this builder
         */
        public OptionsBuilder withEntityNamedFieldsAndInvoker(String entityName,
                                                              String extensionName,
                                                              String invokerId,
                                                              String... fieldSpecs) {

            withEntityNamedAndFields(entityName, fieldSpecs);
            Map<String, Object> entity = workspaceEntities.get(workspaceEntities.size() - 1);
            entity.put("isCatalogEntity", false);
            List<Map<String, Object>> invokers = new ArrayList<>();
            Map<String, Object> invoker = new LinkedHashMap<>();
            invoker.put("extensionName", extensionName);
            invoker.put("invokerId", invokerId);
            invoker.put("invokerName", extensionName);
            invokers.add(invoker);
            entity.put("invokers", invokers);
            return this;
        }

        /**
         * Convenience: appends a {@code current}-scope context variable to the JSON-encoded
         * {@code ContextVariable} string. The production LLM consults this list to resolve
         * references like {@code current.amount} — if the variable isn't present, the LLM
         * repeatedly asks the user to define it and the conversation stalls.
         *
         * @param name      variable name (e.g. {@code "amount"})
         * @param fieldType Krista field type (e.g. {@code "Number"}, {@code "Text"})
         * @return this builder
         */
        public OptionsBuilder withCurrentVariable(String name, String fieldType) {

            String var = "{\"type\":\"com.krista.net.model.conv.AIContextVariable\""
                    + ",\"name\":\"" + name + "\""
                    + ",\"fieldType\":\"" + fieldType + "\""
                    + ",\"scope\":\"current\""
                    + ",\"subAIContextVariables\":[]"
                    + ",\"metaData\":{}}";
            String existing = (String) root.getOrDefault("ContextVariable", "[]");
            String trimmed = existing.trim();
            String combined;
            if (trimmed.equals("[]") || trimmed.isEmpty()) {
                combined = "[" + var + "]";
            } else {
                combined = trimmed.substring(0, trimmed.length() - 1) + "," + var + "]";
            }
            root.put("ContextVariable", combined);
            return this;
        }

        /**
         * Convenience: adds a synthetic catalog request by name + extension. Inputs are specified
         * as {@code "name:Text"} pairs; default request_type is CHANGE_SYSTEM.
         *
         * @param requestName   request's display name
         * @param extensionName extension that exposes the request
         * @param inputSpecs    each {@code "<name>:<dataType>"} input parameter
         * @return this builder
         */
        public OptionsBuilder withRequestNamed(String requestName, String extensionName, String... inputSpecs) {

            return withRequestNamedTyped(requestName, extensionName, "CHANGE_SYSTEM", inputSpecs);
        }

        /**
         * Like {@link #withRequestNamed}, but lets the caller pin {@code request_type} —
         * use {@code "WAIT_FOR_EVENT"} for event-trigger tests, {@code "QUERY_SYSTEM"} for
         * read-only requests, {@code "CHANGE_SYSTEM"} for mutating ones.
         *
         * @param requestName   request's display name
         * @param extensionName extension that exposes the request
         * @param requestType   one of {@code QUERY_SYSTEM}, {@code CHANGE_SYSTEM}, {@code WAIT_FOR_EVENT}
         * @param inputSpecs    each {@code "<name>:<dataType>"} input parameter
         * @return this builder
         */
        public OptionsBuilder withRequestNamedTyped(String requestName, String extensionName,
                                                    String requestType, String... inputSpecs) {

            String slug = (requestName + "_" + extensionName).replaceAll("[^A-Za-z0-9]", "_").toLowerCase();
            String requestId = "localDomainRequest_test_" + slug + "_0001";
            String invokerId = "INV_test_" + extensionName.replaceAll("[^A-Za-z0-9]", "_").toLowerCase() + "_0001";
            Map<String, Object> top = new LinkedHashMap<>();
            Map<String, Object> request = new LinkedHashMap<>();
            Map<String, Map<String, Object>> inputs = new LinkedHashMap<>();
            List<Map<String, Object>> inputParameters = new ArrayList<>();
            for (String spec : inputSpecs) {
                int colon = spec.indexOf(':');
                String inputName = colon < 0 ? spec : spec.substring(0, colon);
                String dataType = colon < 0 ? "Text" : spec.substring(colon + 1);
                String fqn = "com.krista.fields." + dataType;
                Map<String, Object> input = new LinkedHashMap<>();
                input.put("name", inputName);
                input.put("type", fqn);
                inputs.put(inputName, input);
                Map<String, Object> param = new LinkedHashMap<>();
                param.put("type", "com.krista.net.model.catalog.Parameter");
                param.put("name", inputName);
                param.put("valueType", fqn);
                inputParameters.add(param);
            }
            top.put("invokerId", invokerId);
            top.put("inputs", inputs);
            top.put("requestName", requestName);
            top.put("extensionName", extensionName);
            request.put("name", requestName);
            request.put("localId", requestId);
            request.put("description", requestName);
            request.put("write", false);
            request.put("inputParameters", inputParameters);
            request.put("outputParameters", new ArrayList<>());
            request.put("request_type", requestType);
            top.put("request", request);
            requests.put(requestId + "_" + invokerId, top);
            return this;
        }

        /**
         * Sets the {@code hasEntityReference} flag and the {@code entityMetadataSummary} text.
         *
         * @param summary human-readable summary that the Phase 2 prompt receives
         * @return this builder
         */
        public OptionsBuilder withEntitySummary(String summary) {

            root.put("hasEntityReference", true);
            root.put("entityMetadataSummary", summary);
            return this;
        }

        /**
         * Adds the {@code enrichedEntities} list (after ENTITY_FULL_DEFINITION).
         *
         * @param enriched the converted-format enriched entities
         * @return this builder
         */
        public OptionsBuilder withEnrichedEntities(List<Map<String, Object>> enriched) {

            root.put("enrichedEntities", enriched);
            return this;
        }

        /**
         * Builds the JSON string suitable for the catalog method's {@code options} parameter.
         *
         * @return the options JSON string
         */
        public String build() {

            if (!workspaceEntities.isEmpty()) {
                root.put("workspaceEntitiesMetaData", workspaceEntities);
            }
            if (!requests.isEmpty()) {
                root.put("requests", requests);
            }
            if (!conversations.isEmpty()) {
                root.put("conversations", conversations);
            }
            return GSON.toJson(root);
        }

        /**
         * Returns the accumulated options as a mutable map. Tests that need to inject unusual
         * keys reach for this rather than {@link #build()}.
         *
         * @return the underlying root map
         */
        public Map<String, Object> asMap() {

            if (!workspaceEntities.isEmpty()) {
                root.put("workspaceEntitiesMetaData", workspaceEntities);
            }
            if (!requests.isEmpty()) {
                root.put("requests", requests);
            }
            if (!conversations.isEmpty()) {
                root.put("conversations", conversations);
            }
            return root;
        }
    }

    /**
     * Fluent builder for the {@code conversationDefinition} JSON parameter.
     *
     * <p>Default shape: empty conversation in TEST mode with placeholder workspace / topic ids
     * and zero steps. Tests opt in to specific steps via {@link #withStep(Map)}.</p>
     */
    public static final class ConversationBuilder {

        private final Map<String, Object> root = new LinkedHashMap<>();
        private final List<Map<String, Object>> steps = new ArrayList<>();

        private ConversationBuilder() {

            // Empty default. The ConversationDefinitionDeserializer treats missing fields as null,
            // so an empty object parses cleanly. Tests opt in to specific fields via the with*
            // methods below.
        }

        /**
         * Replaces the conversation identifier.
         *
         * @param conversationId KristaId string (e.g. {@code CD_xxx})
         * @return this builder
         */
        public ConversationBuilder withConversationId(String conversationId) {

            root.put("id", Map.of("id", conversationId));
            return this;
        }

        /**
         * Sets the conversation title.
         *
         * @param title human-readable title
         * @return this builder
         */
        public ConversationBuilder withTitle(String title) {

            root.put("title", title);
            return this;
        }

        /**
         * Appends one step to the conversation's {@code steps} list.
         *
         * @param step the step JSON as a map
         * @return this builder
         */
        public ConversationBuilder withStep(Map<String, Object> step) {

            steps.add(step);
            return this;
        }

        /**
         * Builds the conversationDefinition JSON.
         *
         * @return the JSON string
         */
        public String build() {

            root.put("steps", steps);
            return GSON.toJson(root);
        }
    }
}
