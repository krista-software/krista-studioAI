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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.*;
import static app.krista.extensions.ai.studio_ai.constants.KristaFieldTypeMap.KRISTA_FIELD_MAP;
import static app.krista.extensions.ai.studio_ai.step_json_builder.MakeADecisionStepBuilder.getArgumentExpression;
import static app.krista.extensions.ai.studio_ai.step_json_builder.MakeADecisionStepBuilder.getCategory;
import static app.krista.extensions.ai.studio_ai.step_json_builder.manage_info.EntityFieldBuilder.*;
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
            public void buildListOfEntityActions(ObjectNode jsonNode, Map<String, Object> infoItem, List<Map<String, Object>> entitySubFields) {
                listActionBuilder.buildListOfEntityActions(jsonNode, infoItem, entitySubFields);
            }

            @Override
            public void buildListActions(ObjectNode jsonNode, Map<String, Object> infoItem, String innerFieldType) {
                listActionBuilder.buildListActions(jsonNode, infoItem, innerFieldType);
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
            public void processJsonStringValue(ObjectNode itemSubFieldValues, String jsonValue) {
                nestedFieldProcessor.processJsonStringValue(itemSubFieldValues, jsonValue);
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
    public String get(Map<String, Object> context, List<AIContextVariable> contextVariables, Map<String, Object> optionsSettings, String query, LLMService llmService, Entities registry) {
        Gson gson = new GsonBuilder()
                .registerTypeAdapter(ConversationStep.class, new ConversationStepDeserializer())
                .create();
        ConversationStep step = gson.fromJson(stepJson, ConversationStep.class);
        try {
            // Create EntityService for common entity operations
            EntityService entityService = new EntityService(registry);
            EntityInfoItemBuilder entityBuilder = new EntityInfoItemBuilder();

            // Step 1: Detect entity reference in query
            boolean hasEntityReference = entityService.detectEntityReference(query);

            // Step 2-5: If entity detected, identify and enrich via EntityService
            List<Map<String, String>> identifiedEntities = new ArrayList<>();
            if (hasEntityReference) {
                LOGGER.info("Entity reference detected - using EntityService for identification and enrichment");

                // Step 2: Extract full entity data
                List<Map<String, Object>> fullEntityData = entityService.extractFullEntityData(optionsSettings);

                // Step 3: Identify entities via LLM
                List<Map<String, String>> llmIdentifiedEntities = entityService.identifyEntitiesInQuery(query, fullEntityData, llmService);

                // Step 4: Enrich with field definitions from KSDK
                identifiedEntities = entityService.enrichEntitiesWithDefinitions(llmIdentifiedEntities, optionsSettings);
                LOGGER.info("EntityService enriched {} entities with field definitions", identifiedEntities.size());
            }

            // Step 5: Build entity metadata summary for LLM prompt
            Map<String, Object> effectiveOptionsSettings = optionsSettings;
            if (effectiveOptionsSettings == null) {
                effectiveOptionsSettings = new HashMap<>();
            }
            effectiveOptionsSettings.put(HAS_ENTITY_REFERENCE, hasEntityReference);

            if (hasEntityReference && optionsSettings != null && !identifiedEntities.isEmpty()) {
                String entityMetadataSummary = entityService.buildEntityMetadataSummary(identifiedEntities, optionsSettings);
                if (entityMetadataSummary != null && !entityMetadataSummary.isEmpty()) {
                    effectiveOptionsSettings.put(ENTITY_METADATA_SUMMARY, entityMetadataSummary);
                }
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
        buildStandardFields(jsonNode, infoItem, fieldType);

        // Handle the 'value' field dynamically (Map instead of String) - but not for MultiField
        if (!fieldType.equalsIgnoreCase("MultiField")) {
            buildValueField(jsonNode, infoItem, query, contextVariables, optionsSettings, llmService, objectMapper);
        }

        // Handle the `field` section replacements
        buildFieldSection(jsonNode, infoItem, fieldType, contextVariables, optionsSettings,
                identifiedEntities != null ? identifiedEntities : new ArrayList<>());

        return jsonNode.toString();
    }

    // isEntitySubfieldPath, findContextVariableByPath moved to EntityFieldBuilder

    private void buildStandardFields(ObjectNode jsonNode, Map<String, Object> infoItem, String fieldType) {
        // Set standard fields
        String infoType = getStringValue(infoItem, "infoType");
        if (infoType != null && infoType.equalsIgnoreCase("Field")) {
            jsonNode.put("infoType", getInfoType(fieldType));
        } else if (infoType != null && infoType.equalsIgnoreCase("Simple")) {
            // Preserve "Simple" infoType (used for Entity subfield operations)
            jsonNode.put("infoType", "Simple");
        } else {
            jsonNode.put("infoType", "Context");
        }

        jsonNode.put("operationType", StringUtils.capitalize(getStringValue(infoItem, "operationType").toLowerCase()));

        String frameValue = getStringValue(infoItem, "frame");
        if (frameValue != null && !frameValue.isEmpty()) {
            jsonNode.put("frame", frameValue);
        }

        String variableName = getStringValue(infoItem, "variableName");
        String operationType = getStringValue(infoItem, "operationType");

        // For Update operations, set variable to current.fieldName if variableName is null
        if ("Update".equalsIgnoreCase(operationType) && variableName == null) {
            String fieldName = getStringValue(infoItem, "fieldName");
            if (fieldName != null) {
                jsonNode.put("variable", "current." + fieldName);
            } else {
                jsonNode.put("variable", getVariable(variableName));
            }
        } else {
            jsonNode.put("variable", getVariable(variableName));
        }
    }

    private void buildValueField(ObjectNode jsonNode, Map<String, Object> infoItem, String query, List<AIContextVariable> contextVariables, Map<String, Object> optionsSettings, LLMService llmService, ObjectMapper objectMapper) {
        Map<String, Object> processedValueMap = ExpressionFormatUtils.processValue(
                infoItem, query, contextVariables, optionsSettings, llmService, GSON,
                (q, cv) -> getCategory(q, cv, llmService),
                (cat, arg, cv, os, lm) -> getArgumentExpression(cat, arg, cv, os, lm));
        if (processedValueMap != null && !processedValueMap.isEmpty()) {
            jsonNode.set("value", objectMapper.convertValue(processedValueMap, JsonNode.class));
        }
    }

    private void buildFieldSection(ObjectNode jsonNode, Map<String, Object> infoItem, String fieldType,
                                   List<AIContextVariable> contextVariables, Map<String, Object> optionsSettings,
                                   List<Map<String, Object>> identifiedEntities) {
        ObjectNode fieldNode = jsonNode.putObject("field");
        String fieldName = getStringValue(infoItem, "fieldName");
        fieldNode.put("name", fieldName != null ? fieldName : "defaultFieldName");
        fieldNode.put("fieldType", fieldType != null ? KRISTA_FIELD_MAP.get(fieldType) : "Text");

        // Check if this is a subfield operation (variableName contains dot)
        String variableName = getStringValue(infoItem, "variableName");
        boolean isSubfieldOperation = false;
        String fullVariablePath = variableName;

        if (variableName != null && variableName.contains(".")) {
            isSubfieldOperation = true;
            LOGGER.info("Building subfield structure: variableName='{}', fieldType='{}'", variableName, fieldType);
        } else if (variableName != null && contextVariables != null) {
            // Auto-detect if this field is actually a subfield of an Entity/MultiField
            // This handles cases where LLM returns just "Hobies" instead of "StudentEntity.Hobies"
            String detectedFullPath = ContextVariableUtils.detectSubfieldFullPath(variableName, contextVariables);
            if (detectedFullPath != null) {
                isSubfieldOperation = true;
                fullVariablePath = detectedFullPath;
                LOGGER.info("Auto-detected subfield: '{}' → '{}'", variableName, fullVariablePath);

                // Update the variable in jsonNode to use the full path
                jsonNode.put("variable", "current." + fullVariablePath);
            }
        }

        if (isSubfieldOperation) {
            // Build field attributes from context variable
            buildSubfieldAttributes(fieldNode, fullVariablePath, fieldName, contextVariables, optionsSettings);

            // Build parentMap with nested structure
            buildNestedParentMap(jsonNode, fullVariablePath, contextVariables, optionsSettings, identifiedEntities);
        }

        // Build field structure based on type
        // For Complex fields (Address, Location, etc.), always build subFieldValues even for subfield operations
        // For List fields, always build actions even for subfield operations (e.g., StudentEntity.Hobies)
        // For other types, only build if not a subfield operation
        if (isComplexFieldType(fieldType)) {
            // Complex fields need subFieldValues built from innerFieldType
            FieldValueProcessor.buildComplexField(fieldNode, jsonNode, infoItem);
        } else if (fieldType.equalsIgnoreCase("List")) {
            // List fields need actions array built, even when they are subfields
            // Example: StudentEntity.Hobies (List is a subfield of Entity)
            listFieldBuilder.buildListField(fieldNode, jsonNode, infoItem, identifiedEntities, optionsSettings, contextVariables);
        } else if (!isSubfieldOperation) {
            // For non-complex, non-List fields, only build structure if not a subfield operation
            if (fieldType.equalsIgnoreCase("MultiField")) {
                multiFieldBuilder.buildMultiField(fieldNode, jsonNode, infoItem, identifiedEntities, optionsSettings);
            } else {
                // Pass infoItem and fieldType to handle PickOne/PickList/Checkboxes options
                buildStandardField(fieldNode, infoItem, fieldType);
            }
        }
    }

    /**
     * Build field attributes for a subfield operation.
     * Extracts attributes from the context variable's subfield definition.
     */
    private void buildSubfieldAttributes(ObjectNode fieldNode, String variableName, String fieldName,
                                         List<AIContextVariable> contextVariables, Map<String, Object> optionsSettings) {
        // Find the subfield in context to get its attributes
        AIContextVariable subfieldVar = findContextVariableByPath(variableName, contextVariables);

        if (subfieldVar != null) {
            LOGGER.info("Found subfield in context: name='{}', fieldType='{}'", subfieldVar.getName(), subfieldVar.getFieldType());

            // Build attributes based on field type
            ObjectNode attributesNode = fieldNode.putObject("attributes");

            // For EntityReference subfields, add entityTypeDomain
            if ("EntityReference".equalsIgnoreCase(subfieldVar.getFieldType()) && subfieldVar.getMetaData() != null) {
                Map<String, Object> entityMetadata = EntityInfoItemAIAssistBuilder.extractEntityMetadataFromContext(subfieldVar);
                if (entityMetadata != null) {
                    EntityInfoItemAIAssistBuilder.buildEntityAttributes(attributesNode, entityMetadata);
                }
            } else if (isComplexFieldType(subfieldVar.getFieldType())) {
                // For Complex fields (Address, Location, DateRange, etc.), leave attributes empty
                // The subFieldValues will be populated separately
                LOGGER.debug("Complex field '{}' - leaving attributes empty", subfieldVar.getFieldType());
            } else {
                // Add visualWidth for simple fields (Text, Number, etc.)
                attributesNode.put("visualWidth", "S");

                // For Text fields, add trim attribute
                if ("Text".equalsIgnoreCase(subfieldVar.getFieldType())) {
                    attributesNode.put("trim", true);
                }
            }

            // Add field options using utility method
            ManageInfoUtils.addFieldOptions(fieldNode);

            // Add includeInSummary option for Text and Complex fields
            if ("Text".equalsIgnoreCase(subfieldVar.getFieldType()) || isComplexFieldType(subfieldVar.getFieldType())) {
                ObjectNode optionsNode = (ObjectNode) fieldNode.get("options");
                ObjectNode includeInSummaryNode = optionsNode.putObject("includeInSummary");
                includeInSummaryNode.put("fieldType", "Boolean");
                includeInSummaryNode.put("value", false);
            }
        } else {
            LOGGER.warn("Subfield not found in context: {}", variableName);
            // Add default attributes
            ObjectNode attributesNode = fieldNode.putObject("attributes");
            attributesNode.put("visualWidth", "S");

            // Add field options using utility method
            ManageInfoUtils.addFieldOptions(fieldNode);
        }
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
