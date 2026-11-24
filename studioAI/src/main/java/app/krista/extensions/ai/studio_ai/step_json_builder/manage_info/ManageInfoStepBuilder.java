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

package app.krista.extensions.ai.studio_ai.step_json_builder.manage_info;

import app.krista.extensions.ai.studio_ai.deserializers.ConversationStepDeserializer;
import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.dto.ConversationStep;
import app.krista.extensions.ai.studio_ai.service.EntityService;
import app.krista.extensions.ai.studio_ai.service.LLMService;
import app.krista.extensions.ai.studio_ai.service.ManageInfoIntegration;
import app.krista.extensions.ai.studio_ai.step_json_builder.StepJSONBuilder;
import app.krista.ksdk.entities.Entities;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.DEFAULT_ZONE;
import static app.krista.extensions.ai.studio_ai.constants.Constants.GSON;
import static app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.KRISTA_FIELD_MAP;
import static app.krista.extensions.ai.studio_ai.step_json_builder.MakeADecisionStepBuilder.getArgumentExpression;
import static app.krista.extensions.ai.studio_ai.step_json_builder.MakeADecisionStepBuilder.getCategory;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.EntityFieldBuilder.buildNestedParentMap;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.EntityFieldBuilder.findContextVariableByPath;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils.*;

public class ManageInfoStepBuilder implements StepJSONBuilder {
    private final String stepJson;
    private static final Logger LOGGER = LoggerFactory.getLogger(ManageInfoStepBuilder.class);
    private final ListFieldBuilder listFieldBuilder;
    private final ListActionBuilder listActionBuilder;
    private final MultiFieldStructureBuilder multiFieldStructureBuilder;
    private final ItemFieldBuilder itemFieldBuilder;
    private final FieldValueProcessor fieldValueProcessor;
    private final EntityMetadataResolver entityMetadataResolver;
    private final MultiFieldBuilder multiFieldBuilder;
    private final NestedFieldProcessor nestedFieldProcessor;
    private final InfoItemProcessor infoItemProcessor;

    public ManageInfoStepBuilder(String stepJson) {
        this.stepJson = stepJson;
        this.fieldValueProcessor = new FieldValueProcessor();
        this.entityMetadataResolver = new EntityMetadataResolver();
        MultiFieldValueBuilder multiFieldValueBuilder = new MultiFieldValueBuilder(createMultiFieldValueCallback());
        this.nestedFieldProcessor = new NestedFieldProcessor(fieldValueProcessor, multiFieldValueBuilder);
        this.multiFieldBuilder = new MultiFieldBuilder(createMultiFieldBuilderCallback());
        this.listActionBuilder = new ListActionBuilder(createListActionCallback());
        this.multiFieldStructureBuilder = new MultiFieldStructureBuilder(createMultiFieldStructureCallback());
        this.itemFieldBuilder = new ItemFieldBuilder(createItemFieldCallback());
        this.listFieldBuilder = new ListFieldBuilder(createListFieldCallback());
        this.infoItemProcessor = new InfoItemProcessor(this::processInfoItem);
    }

    /**
     * Processes raw InfoItems produced by the ManageInfo orchestration into the final
     * structure expected by preProcessingItems. This is a thin wrapper around
     * InfoItemProcessor that allows external services (e.g., InlineManageInfoService)
     * to reuse ManageInfoStepBuilder's processing pipeline without duplicating logic.
     *
     * @param infoItems           Raw info items from LLM/orchestrator
     * @param contextVariables    Context variables
     * @param optionsSettings     Options/settings (may include entity metadata flags/summary)
     * @param llmService          LLM service
     * @param query               Original query
     * @param identifiedEntities  Identified entities metadata (if any)
     * @param entityBuilder       Entity info item builder
     * @return List of processed info items as Maps
     */
    public List<Map<String, Object>> processRawInfoItems(
            List<Map<String, Object>> infoItems,
            List<AIContextVariable> contextVariables,
            Map<String, Object> optionsSettings,
            LLMService llmService,
            String query,
            List<Map<String, String>> identifiedEntities,
            EntityInfoItemBuilder entityBuilder) {

        return infoItemProcessor.processInfoItems(
                infoItems, contextVariables, optionsSettings, llmService, query, identifiedEntities, entityBuilder);
    }

    /**
     * Creates the callback implementation for ListFieldBuilder.
     * This allows ListFieldBuilder to call back to methods in this class.
     */
    private ListFieldBuilder.ListFieldCallback createListFieldCallback() {
        return new ListFieldBuilder.ListFieldCallback() {
            @Override
            public void buildMultiFieldStructure(ObjectNode fieldObj, Map<String, Object> fieldDef) {
                multiFieldStructureBuilder.buildMultiFieldStructure(fieldObj, fieldDef);
            }

            @Override
            public void buildListOfMultiFieldActions(ObjectNode jsonNode, Map<String, Object> infoItem, List<Map<String, Object>> fieldDefinitions) {
                listActionBuilder.buildListOfMultiFieldActions(jsonNode, infoItem, fieldDefinitions);
            }

            @Override
            public void buildListOfEntityActions(ObjectNode jsonNode, Map<String, Object> infoItem, List<Map<String, Object>> entitySubFields, Map<String, Object> optionsSettings) {
                listActionBuilder.buildListOfEntityActions(jsonNode, infoItem, entitySubFields, optionsSettings);
            }

            @Override
            public void buildListActions(ObjectNode jsonNode, Map<String, Object> infoItem, String innerFieldType, Map<String, Object> optionsSettings) {
                listActionBuilder.buildListActions(jsonNode, infoItem, innerFieldType, optionsSettings);
            }

            @Override
            public void buildItemField(ObjectNode jsonNode, List<Map<String, Object>> fieldDefinitions) {
                itemFieldBuilder.buildItemField(jsonNode, fieldDefinitions);
            }

            @Override
            public void buildItemFieldForSimpleList(ObjectNode jsonNode, String innerFieldType) {
                itemFieldBuilder.buildItemFieldForSimpleList(jsonNode, innerFieldType);
            }

            @Override
            public void buildItemFieldForEntity(ObjectNode jsonNode, String entityName, List<Map<String, Object>> entitySubFields, Map<String, Object> entityMetadata) {
                itemFieldBuilder.buildItemFieldForEntity(jsonNode, entityName, entitySubFields, entityMetadata);
            }

            @Override
            public String detectEntityFromContextVariable(String fieldName, List<AIContextVariable> contextVariables, Map<String, Object> optionsSettings) {
                return entityMetadataResolver.detectEntityFromContextVariable(fieldName, contextVariables, optionsSettings);
            }

            @Override
            public Map<String, Object> extractEntityMetadataFromOptionsSettings(String entityName, Map<String, Object> optionsSettings) {
                return entityMetadataResolver.extractEntityMetadataFromOptionsSettings(entityName, optionsSettings);
            }

            @Override
            public Map<String, Object> extractEntityMetadataFromContextVariable(String fieldName, List<AIContextVariable> contextVariables) {
                return entityMetadataResolver.extractEntityMetadataFromContextVariable(fieldName, contextVariables);
            }
        };
    }

    /**
     * Creates the callback implementation for ListActionBuilder.
     * This allows ListActionBuilder to call back to methods in this class.
     */
    private ListActionBuilder.ListActionCallback createListActionCallback() {
        return new ListActionBuilder.ListActionCallback() {
            @Override
            public void processFieldValuesList(ObjectNode itemSubFieldValues, List<Map<String, Object>> fieldValues) {
                nestedFieldProcessor.processFieldValuesList(itemSubFieldValues, fieldValues);
            }

            @Override
            public void processFieldValuesList(ObjectNode itemSubFieldValues, List<Map<String, Object>> fieldValues, List<Map<String, Object>> fieldDefinitions) {
                nestedFieldProcessor.processFieldValuesList(itemSubFieldValues, fieldValues, fieldDefinitions);
            }

            @Override
            public void processJsonStringValue(ObjectNode itemSubFieldValues, String jsonValue, List<Map<String, Object>> fieldDefinitions) {
                nestedFieldProcessor.processJsonStringValue(itemSubFieldValues, jsonValue, fieldDefinitions);
            }
        };
    }

    /**
     * Creates the callback implementation for MultiFieldStructureBuilder.
     * This allows MultiFieldStructureBuilder to call back to methods in this class.
     */
    private MultiFieldStructureBuilder.MultiFieldStructureCallback createMultiFieldStructureCallback() {
        return new MultiFieldStructureBuilder.MultiFieldStructureCallback() {
            @Override
            public void addFieldOptions(ObjectNode fieldObj) {
                app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils.addFieldOptions(fieldObj);
            }

            @Override
            public void addPickOptionsToAttributes(ObjectNode attributesNode, Map<String, Object> fieldDef) {
                app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils.addPickOptionsToAttributes(attributesNode, fieldDef);
            }
        };
    }

    /**
     * Creates the callback implementation for ItemFieldBuilder.
     * This allows ItemFieldBuilder to call back to methods in this class.
     */
    private ItemFieldBuilder.ItemFieldCallback createItemFieldCallback() {
        return new ItemFieldBuilder.ItemFieldCallback() {
            @Override
            public void buildMultiFieldStructure(ObjectNode fieldObj, Map<String, Object> fieldDef) {
                multiFieldStructureBuilder.buildMultiFieldStructure(fieldObj, fieldDef);
            }

            @Override
            public void addPickOptionsToAttributes(ObjectNode attributesNode, Map<String, Object> fieldDef) {
                app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils.addPickOptionsToAttributes(attributesNode, fieldDef);
            }

            @Override
            public void addFieldOptions(ObjectNode fieldObj) {
                app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils.addFieldOptions(fieldObj);
            }
        };
    }

    /**
     * Creates the callback implementation for MultiFieldValueBuilder.
     * This allows MultiFieldValueBuilder to call back to methods in this class.
     */
    private MultiFieldValueBuilder.MultiFieldValueCallback createMultiFieldValueCallback() {
        return new MultiFieldValueBuilder.MultiFieldValueCallback() {
            @Override
            public void processListFieldValue(ObjectNode itemSubFieldValues, String fieldName, String value) {
                fieldValueProcessor.processListFieldValue(itemSubFieldValues, fieldName, value);
            }

            @Override
            public void processRegularFieldValue(ObjectNode itemSubFieldValues, String fieldName, String value, String type) {
                fieldValueProcessor.processRegularFieldValue(itemSubFieldValues, fieldName, value, type);
            }

            @Override
            public void processRegularFieldValue(ObjectNode itemSubFieldValues, String fieldName, String value, String type, String fieldValueType) {
                fieldValueProcessor.processRegularFieldValue(itemSubFieldValues, fieldName, value, type, fieldValueType);
            }
        };
    }

    /**
     * Creates the callback implementation for MultiFieldBuilder.
     */
    private MultiFieldBuilder.MultiFieldBuilderCallback createMultiFieldBuilderCallback() {
        return new MultiFieldBuilder.MultiFieldBuilderCallback() {
            @Override
            public void addFieldOptions(ObjectNode fieldObj) {
                app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils.addFieldOptions(fieldObj);
            }

            @Override
            public void addFieldOptions(ObjectNode fieldObj, boolean required) {
                app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils.addFieldOptions(fieldObj, required);
            }

            @Override
            public void addPickOptionsToAttributes(ObjectNode attributesNode, Map<String, Object> fieldDef) {
                app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.ManageInfoUtils.addPickOptionsToAttributes(attributesNode, fieldDef);
            }
        };
    }

    @Override
    @SuppressWarnings("unchecked")
    public String get(Map<String, Object> context, List<AIContextVariable> contextVariables, Map<String, Object> optionsSettings, String query, LLMService llmService, Entities registry) {
        Gson gson = new GsonBuilder()
                .registerTypeAdapter(ConversationStep.class, new ConversationStepDeserializer())
                .disableHtmlEscaping()
                .create();
        ConversationStep step = gson.fromJson(stepJson, ConversationStep.class);
        try {
            // Set timezone for date/time conversion
            String zone = optionsSettings != null ? (String) optionsSettings.get("KristaTimeZone") : null;
            ZoneId zoneId = zone == null ? DEFAULT_ZONE : ZoneId.of(zone);
            LOGGER.info("[DATE-CONVERSION] Extracted timezone from optionsSettings: '{}' → ZoneId: {}", zone, zoneId);
            fieldValueProcessor.setZoneId(zoneId);
            LOGGER.info("[DATE-CONVERSION] Timezone configured for FieldValueProcessor: {}", zoneId);

            // Create EntityService for common entity operations
            EntityService entityService = new EntityService(registry);
            EntityInfoItemBuilder entityBuilder = new EntityInfoItemBuilder();
            entityBuilder.setZoneId(zoneId);
            LOGGER.info("[DATE-CONVERSION] Timezone configured for EntityInfoItemBuilder: {}", zoneId);

            // Extract identified entities from optionsSettings.workspaceEntitiesMetaData if available
            // This is populated by the Analysis phase in bi-directional flow
            List<Map<String, String>> identifiedEntities = new ArrayList<>();

            Map<String, Object> effectiveOptionsSettings = optionsSettings;
            if (effectiveOptionsSettings == null) {
                effectiveOptionsSettings = new HashMap<>();
            }

            // Check if workspaceEntitiesMetaData is available (from Analysis phase or platform)
            Object workspaceEntitiesObj = effectiveOptionsSettings.get("workspaceEntitiesMetaData");
            if (workspaceEntitiesObj instanceof List) {
                List<Map<String, Object>> workspaceEntities = (List<Map<String, Object>>) workspaceEntitiesObj;
                LOGGER.info("Found {} entities in workspaceEntitiesMetaData, converting to identifiedEntities format", workspaceEntities.size());

                // Convert workspaceEntitiesMetaData to identifiedEntities format (Map<String, String>)
                for (Map<String, Object> entity : workspaceEntities) {
                    Map<String, String> identifiedEntity = new HashMap<>();
                    // Copy all fields as strings
                    for (Map.Entry<String, Object> entry : entity.entrySet()) {
                        if (entry.getValue() != null) {
                            identifiedEntity.put(entry.getKey(), entry.getValue().toString());
                        }
                    }
                    identifiedEntities.add(identifiedEntity);
                }
                LOGGER.info("Converted {} entities to identifiedEntities format", identifiedEntities.size());
            } else {
                LOGGER.info("No workspaceEntitiesMetaData found in optionsSettings, identifiedEntities will be empty");
            }

            // EXISTING FUNCTIONALITY - UNCHANGED
            LOGGER.info("Router response (context): {}", context);
            String routerResponse = GSON.toJson(context);
            LOGGER.info("Router response JSON: {}", routerResponse);
            List<Map<String, Object>> infoItems = ManageInfoIntegration.getInfoItems(
                    contextVariables, query, llmService, routerResponse, identifiedEntities, effectiveOptionsSettings);

            if (infoItems == null || infoItems.isEmpty()) {
                LOGGER.warn("Orchestrator returned no InfoItems");
                return gson.toJson(step);
            }

            // Process infoItems - pass identifiedEntities and entityBuilder for Entity field processing
            List<Map<String, Object>> processedInfoItems = infoItemProcessor.processInfoItems(
                    infoItems, contextVariables, effectiveOptionsSettings, llmService, query,
                    identifiedEntities, entityBuilder);

            // Log final processed infoItems
            LOGGER.info("Final processed infoItems count: {}", processedInfoItems.size());
            for (int i = 0; i < processedInfoItems.size(); i++) {
                LOGGER.info("Final infoItem[{}]: {}", i, GSON.toJson(processedInfoItems.get(i)));
            }

            step.setInfoItems(processedInfoItems);
            return gson.toJson(step);
        } catch (Exception e) {
            LOGGER.error("Error generating ConversationStep for query: {}. Error: {}", query, e.getMessage(), e);
            return gson.toJson(step);
        }
    }

    // getInfoItems, processEntityInfoItem moved to InfoItemProcessor

    private String processInfoItem(Map<String, Object> infoItem, String query, List<AIContextVariable> contextVariables,
                                   Map<String, Object> optionsSettings, LLMService llmService,
                                   List<Map<String, Object>> identifiedEntities) {
        if (infoItem == null) {
            LOGGER.warn("Received null infoItem, returning empty JSON object.");
            return "{}";
        }

        // Subfield operations (variableName contains dot) should be handled as Simple operations with parentMap
        // No transformation needed - the parentMap will be built later in buildFieldSection
        String operationType = getStringValue(infoItem, "operationType");
        String variableName = getStringValue(infoItem, "variableName");
        String fieldType = getStringValue(infoItem, "fieldType");

        if (("Update".equalsIgnoreCase(operationType) || "Delete".equalsIgnoreCase(operationType)) &&
                variableName != null && variableName.contains(".")) {
            LOGGER.info("Detected {} operation on subfield: variableName='{}', fieldType='{}'",
                    operationType, variableName, fieldType);
        }

        ObjectMapper objectMapper = new ObjectMapper();
        ObjectNode jsonNode = objectMapper.createObjectNode();

        if (fieldType == null || fieldType.equalsIgnoreCase("unsupported")) {
            LOGGER.warn("Received unsupported fieldType, returning empty JSON object.");
            return "{}";
        }

        // Build standard fields
        InfoItemFieldBuilder.buildStandardFields(jsonNode, infoItem, fieldType, contextVariables);

        // Convert fieldValue to actions array for List fields when LLM returns Simple infoType
        if (fieldType != null && fieldType.equalsIgnoreCase("List")) {
            InfoItemFieldBuilder.convertFieldValueToActionsForList(infoItem);
        }

        // Handle the 'value' field dynamically (Map instead of String) - but not for MultiField and List
        if (!fieldType.equalsIgnoreCase("MultiField") && !fieldType.equalsIgnoreCase("List")) {
            InfoItemFieldBuilder.buildValueField(jsonNode, infoItem, query, contextVariables, optionsSettings, llmService, objectMapper);
        }

        // Handle the `field` section replacements
        FieldSectionBuilder.buildFieldSection(jsonNode, infoItem, fieldType, contextVariables, optionsSettings,
                identifiedEntities != null ? identifiedEntities : new ArrayList<>(),
                listFieldBuilder, multiFieldBuilder);

        // Add displayLabel at root level if present in infoItem
        String displayLabel = getStringValue(infoItem, "displayLabel");
        if (displayLabel != null && !displayLabel.isEmpty()) {
            jsonNode.put("displayLabel", displayLabel);
            LOGGER.debug("Added displayLabel: {}", displayLabel);
        }

        return jsonNode.toString();
    }



    /**
     * Add attributes for Complex field types (DateRange, DateTimeRange, Address, Location).
     * Tries to get attributes from entity field definition in optionsSettings, falls back to defaults.
     */
    private void addComplexFieldAttributes(ObjectNode attributesNode, String fieldType, String variableName,
                                           Map<String, Object> optionsSettings) {
        // Try to get attributes from entity field definition
        Map<String, Object> entityFieldAttributes = getEntityFieldAttributes(variableName, optionsSettings);

        if (entityFieldAttributes != null && !entityFieldAttributes.isEmpty()) {
            // Use attributes from entity field definition
            LOGGER.info("Using entity field attributes for '{}': {}", variableName, entityFieldAttributes);
            for (Map.Entry<String, Object> entry : entityFieldAttributes.entrySet()) {
                String key = entry.getKey();
                Object value = entry.getValue();
                if (value instanceof Boolean) {
                    attributesNode.put(key, (Boolean) value);
                } else if (value instanceof Integer) {
                    attributesNode.put(key, (Integer) value);
                } else if (value instanceof String) {
                    attributesNode.put(key, (String) value);
                }
            }
        } else {
            // Fall back to default attributes based on field type
            LOGGER.info("No entity field attributes found for '{}', using defaults for type '{}'", variableName, fieldType);
            switch (fieldType) {
                case "DateTimeRange":
                    attributesNode.put("allowPast", true);
                    attributesNode.put("allowFuture", true);
                    attributesNode.put("defaultTimeSpan", 1);
                    attributesNode.put("visualWidth", "M");
                    break;
                case "DateRange":
                    attributesNode.put("allowPast", true);
                    attributesNode.put("allowToday", true);
                    attributesNode.put("allowFuture", true);
                    attributesNode.put("defaultTimeSpan", 1);
                    break;
                case "Address", "Location":
                    attributesNode.put("visualWidth", "M");
                    break;
            }
        }
    }

    /**
     * Get entity field attributes from optionsSettings for a subfield.
     * Extracts attributes from the identified entity's field definition.
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> getEntityFieldAttributes(String variableName, Map<String, Object> optionsSettings) {
        if (optionsSettings == null || !variableName.contains(".")) {
            return null;
        }

        // Parse variableName: "customerInfo.Date range" → entity="customerInfo", field="Date range"
        String[] parts = variableName.split("\\.", 2);
        if (parts.length != 2) {
            return null;
        }
        String fieldName = parts[1];

        // Get identified entities from optionsSettings
        Object identifiedEntitiesObj = optionsSettings.get("identifiedEntities");
        if (!(identifiedEntitiesObj instanceof List)) {
            return null;
        }

        List<Map<String, Object>> identifiedEntities = (List<Map<String, Object>>) identifiedEntitiesObj;
        for (Map<String, Object> entity : identifiedEntities) {
            // Check if this is the right entity (match by checking if it has the field)
            Object fieldsObj = entity.get("fields");
            if (!(fieldsObj instanceof List)) {
                continue;
            }

            List<Map<String, Object>> fields = (List<Map<String, Object>>) fieldsObj;
            for (Map<String, Object> field : fields) {
                String name = (String) field.get("name");
                if (fieldName.equalsIgnoreCase(name)) {
                    // Found the field! Get its attributeValues
                    Object attributeValuesObj = field.get("attributeValues");
                    if (attributeValuesObj instanceof Map) {
                        LOGGER.info("Found entity field attributes for '{}': {}", variableName, attributeValuesObj);
                        return (Map<String, Object>) attributeValuesObj;
                    }
                }
            }
        }

        return null;
    }

    private boolean isComplexFieldType(String fieldType) {
        return fieldType != null && (
                fieldType.equalsIgnoreCase("Address") ||
                        fieldType.equalsIgnoreCase("Location") ||
                        fieldType.equalsIgnoreCase("DateRange") ||
                        fieldType.equalsIgnoreCase("DateTimeRange") ||
                        fieldType.equalsIgnoreCase("TimeRange")
        );
    }
}
