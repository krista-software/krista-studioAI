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

import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

import static app.krista.extensions.ai.studio_ai.constants.Constants.*;
import static app.krista.extensions.ai.studio_ai.utils.StepUtils.findVariableInContext;

/**
 * Builder for AI Assist InfoItems.
 * Transforms simplified LLM output into complete InfoItem structure.
 * This is a utility class with only static methods.
 */
public final class ManageInfoAIAssistBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(ManageInfoAIAssistBuilder.class);

    // Confidence threshold constants
    private static final int HIGH_CONFIDENCE_THRESHOLD = 85;
    private static final int LOW_CONFIDENCE_THRESHOLD = 50;

    /**
     * Private constructor to prevent instantiation of utility class.
     */
    private ManageInfoAIAssistBuilder() {
        throw new UnsupportedOperationException("Utility class - cannot be instantiated");
    }

    /**
     * Build complete AI Assist InfoItem from LLM output
     *
     * @param llmOutput          LLM response (simplified structure)
     * @param contextVariables   Available context variables
     * @param identifiedEntities List of identified entities (from entity detection/identification)
     * @param optionsSettings    Options settings containing entity metadata
     * @return Complete InfoItem as Map
     */
    public static Map<String, Object> buildInfoItem(
            Map<String, Object> llmOutput,
            List<AIContextVariable> contextVariables,
            List<Map<String, String>> identifiedEntities,
            Map<String, Object> optionsSettings) {
        try {
            ObjectNode infoItem = OBJECT_MAPPER.createObjectNode();

            // Set root level static fields
            infoItem.put(INFO_TYPE, AI_ASSIST);
            infoItem.putObject(PARENT_MAP);
            infoItem.put(ALLOW_SYSTEM_DELETE, false);

            // Build aiAssist object
            ObjectNode aiAssist = buildAIAssist(llmOutput, contextVariables, identifiedEntities, optionsSettings);
            infoItem.set(AI_ASSIST_FIELD, aiAssist);

            return OBJECT_MAPPER.convertValue(infoItem, Map.class);

        } catch (Exception e) {
            LOGGER.error("Error building AI Assist InfoItem", e);
            return new HashMap<>();
        }
    }

    /**
     * Build aiAssist object from LLM output
     */
    private static ObjectNode buildAIAssist(
            Map<String, Object> llmOutput,
            List<AIContextVariable> contextVariables,
            List<Map<String, String>> identifiedEntities,
            Map<String, Object> optionsSettings) {
        ObjectNode aiAssist = OBJECT_MAPPER.createObjectNode();

        // 1. Build problemStatement
        aiAssist.set(PROBLEM_STATEMENT, buildProblemStatement(llmOutput));

        // 2. Build inputVariableNameTemplates
        aiAssist.set(INPUT_VARIABLE_NAME_TEMPLATES, buildInputVariableNameTemplates(llmOutput, contextVariables));

        // 3. Build inputVariablesTypeMap
        aiAssist.set(INPUT_VARIABLES_TYPE_MAP, buildInputVariablesTypeMap(llmOutput, contextVariables, identifiedEntities, optionsSettings));

        // 4. Build predictionFieldList
        aiAssist.set(PREDICTION_FIELD_LIST, buildPredictionFieldList(llmOutput, contextVariables, identifiedEntities, optionsSettings));

        // 5. Add confidence thresholds (constants)
        aiAssist.put(HIGH_THRESHOLD, HIGH_CONFIDENCE_THRESHOLD);
        aiAssist.put(LOW_THRESHOLD, LOW_CONFIDENCE_THRESHOLD);

        return aiAssist;
    }

    /**
     * Build problemStatement object
     */
    private static ObjectNode buildProblemStatement(Map<String, Object> llmOutput) {
        ObjectNode problemStatement = OBJECT_MAPPER.createObjectNode();
        String statement = (String) llmOutput.get(PROBLEM_STATEMENT);
        problemStatement.put(MESSAGE, "<messageTemplate>" + statement + "</messageTemplate>");
        return problemStatement;
    }

    /**
     * Build inputVariableNameTemplates array
     * LLM provides paths WITHOUT scope (e.g., "rectangle.length")
     * We add scope by looking up the root variable in context
     */
    @SuppressWarnings("unchecked")
    private static ArrayNode buildInputVariableNameTemplates(Map<String, Object> llmOutput, List<AIContextVariable> contextVariables) {
        ArrayNode templates = OBJECT_MAPPER.createArrayNode();
        List<String> inputVariables = (List<String>) llmOutput.get(INPUT_VARIABLES);

        if (inputVariables != null) {
            for (String varPath : inputVariables) {
                // Extract root variable name (before first dot if it exists)
                String rootVarName = varPath.contains(".")
                        ? varPath.substring(0, varPath.indexOf("."))
                        : varPath;

                // Find the root variable in context to get its scope
                AIContextVariable rootVar = findVariableInContext(rootVarName, contextVariables);
                String scope = CURRENT;
                if (rootVar != null && rootVar.getScope() != null && !rootVar.getScope().isEmpty()) {
                    scope = rootVar.getScope();
                }

                // Add scope prefix to the variable path
                templates.add(scope + "." + varPath);
            }
        }
        return templates;
    }

    /**
     * Build inputVariablesTypeMap array
     * Includes: input variables + variables being updated
     * LLM provides paths WITHOUT scope (e.g., "rectangle.length")
     * We create AIContextVariable entries with name WITHOUT scope
     */
    @SuppressWarnings("unchecked")
    private static ArrayNode buildInputVariablesTypeMap(
            Map<String, Object> llmOutput,
            List<AIContextVariable> contextVariables,
            List<Map<String, String>> identifiedEntities,
            Map<String, Object> optionsSettings) {
        ArrayNode typeMap = OBJECT_MAPPER.createArrayNode();

        // Collect all variable paths WITHOUT scope (e.g., "rectangle.length")
        Set<String> allVarPaths = new HashSet<>();

        // 1. Add input variables (without scope)
        List<String> inputVariables = (List<String>) llmOutput.get(INPUT_VARIABLES);
        if (inputVariables != null) {
            allVarPaths.addAll(inputVariables);
        }

        // 2. Add variables being updated (also without scope)
        List<Map<String, Object>> predictionFieldList = (List<Map<String, Object>>) llmOutput.get(PREDICTION_FIELD_LIST);
        if (predictionFieldList != null) {
            for (Map<String, Object> prediction : predictionFieldList) {
                String operationType = (String) prediction.get(OPERATION_TYPE);
                if (OPERATION_TYPE_UPDATE.equals(operationType)) {
                    String variableName = (String) prediction.get(VARIABLE_NAME);
                    if (variableName != null) {
                        allVarPaths.add(variableName);
                    }
                }
            }
        }

        // 3. Build typeMap entries for all collected variable paths
        for (String varPath : allVarPaths) {
            ObjectNode varNode = buildTypeMapEntry(varPath, contextVariables);
            if (varNode != null) {
                typeMap.add(varNode);
            }
        }

        return typeMap;
    }

    /**
     * Build a single typeMap entry for a variable path
     * Input: varPath WITHOUT scope (e.g., "rectangle.length" or "price")
     * Output: AIContextVariable with name WITHOUT scope, scope from root variable
     */
    private static ObjectNode buildTypeMapEntry(
            String varPath,
            List<AIContextVariable> contextVariables) {
        // Extract root variable name (before first dot if it exists)
        String rootVarName = varPath.contains(".")
                ? varPath.substring(0, varPath.indexOf("."))
                : varPath;

        // Find the root variable in context
        AIContextVariable rootVar = findVariableInContext(rootVarName, contextVariables);
        if (rootVar == null) {
            return null;
        }

        // Get scope from root variable
        String scope = rootVar.getScope();
        if (scope == null || scope.isEmpty()) {
            scope = CURRENT;
        }

        // Check if this is a subfield path (varPath contains ".")
        if (varPath.contains(".")) {
            // Extract subfield path (after first dot in varPath)
            String subfieldPath = varPath.substring(varPath.indexOf(".") + 1);

            // Navigate to the subfield using the updated findVariableInContext that supports nested paths
            AIContextVariable subField = findVariableInContext(varPath, contextVariables);
            if (subField != null) {
                // Check if this subfield is an Entity
                if (EntityInfoItemAIAssistBuilder.isEntityVariable(subField)) {
                    LOGGER.info("Building Entity typeMap entry for subfield: {}", varPath);
                    // Extract entity metadata from context variable
                    Map<String, Object> entityMetadata = EntityInfoItemAIAssistBuilder.extractEntityMetadataFromContext(subField);
                    if (entityMetadata != null) {
                        // Build Entity structure with subAIContextVariables and metaData
                        ObjectNode entityNode = OBJECT_MAPPER.createObjectNode();
                        entityNode.put("name", varPath); // WITHOUT scope (e.g., "StudentMultiField.student")
                        entityNode.put("fieldType", "EntityReference");
                        entityNode.put("scope", scope); // Scope from root variable

                        // Build subAIContextVariables from entity field definitions
                        ArrayNode subVariables = entityNode.putArray("subAIContextVariables");
                        buildEntitySubAIContextVariablesForTypeMap(subVariables, entityMetadata);

                        // Add metaData with entityTypeDomain
                        ObjectNode metaDataNode = entityNode.putObject("metaData");
                        buildEntityTypeDomainForTypeMap(metaDataNode, entityMetadata);

                        LOGGER.info("Successfully built Entity typeMap entry for subfield with metaData");
                        return entityNode;
                    }
                }

                // Regular subfield (not Entity)
                // Use the same conversion logic as top-level variables to preserve structure
                ObjectNode subFieldNode = OBJECT_MAPPER.createObjectNode();
                subFieldNode.put("name", varPath); // WITHOUT scope (e.g., "rectangle.length")
                subFieldNode.put("fieldType", subField.getFieldType());
                subFieldNode.put("scope", scope); // Scope from root variable

                // Copy subAIContextVariables from context variable (for complex types like MultiField, List, Address)
                ArrayNode subVars = subFieldNode.putArray("subAIContextVariables");
                if (subField.getSubAIContextVariables() != null) {
                    for (AIContextVariable subVar : subField.getSubAIContextVariables()) {
                        subVars.add(convertAIContextVariableToNode(subVar));
                    }
                }

                // Copy metaData from context variable (for PickOne, PickList, Checkboxes with options)
                if (subField.getMetaData() != null) {
                    subFieldNode.set("metaData", OBJECT_MAPPER.valueToTree(subField.getMetaData()));
                } else {
                    subFieldNode.putNull("metaData");
                }

                return subFieldNode;
            }
        } else {
            // Top-level variable - check if it's an Entity
            if (EntityInfoItemAIAssistBuilder.isEntityVariable(rootVar)) {
                LOGGER.info("Building Entity typeMap entry for: {}", varPath);
                // Extract entity metadata from context variable
                Map<String, Object> entityMetadata = EntityInfoItemAIAssistBuilder.extractEntityMetadataFromContext(rootVar);
                if (entityMetadata != null) {
                    // Build Entity structure for inputVariablesTypeMap
                    return EntityInfoItemAIAssistBuilder.buildEntityInputVariableTypeMap(rootVar, entityMetadata);
                }
            }

            // Regular variable - convert directly
            return convertAIContextVariableToNode(rootVar);
        }

        return null;
    }

    /**
     * Find a subfield within a variable by path (e.g., "length" or "address.city")
     * Delegates to ContextVariableUtils for recursive path navigation.
     */
    private static AIContextVariable findSubFieldInVariable(AIContextVariable parentVar, String subfieldPath) {
        if (parentVar == null || subfieldPath == null) {
            return null;
        }

        // For simple subfield (no dots), use direct lookup
        if (!subfieldPath.contains(".")) {
            return ContextVariableUtils.findSubfield(parentVar, subfieldPath);
        }

        // For nested path, build full path and use path-based lookup
        // Create a temporary list with just the parent variable
        List<AIContextVariable> tempList = new ArrayList<>();
        tempList.add(parentVar);

        // Navigate using the full path from parent
        String fullPath = parentVar.getName() + "." + subfieldPath;
        AIContextVariable result = ContextVariableUtils.findContextVariableByPath(fullPath, tempList);

        // If not found via full path, try direct subfield lookup
        if (result == null) {
            result = ContextVariableUtils.findSubfield(parentVar, subfieldPath);
        }

        return result;
    }

    /**
     * Build predictionFieldList array
     */
    @SuppressWarnings("unchecked")
    private static ArrayNode buildPredictionFieldList(
            Map<String, Object> llmOutput,
            List<AIContextVariable> contextVariables,
            List<Map<String, String>> identifiedEntities,
            Map<String, Object> optionsSettings) {
        ArrayNode predictionFieldList = OBJECT_MAPPER.createArrayNode();
        List<Map<String, Object>> predictions = (List<Map<String, Object>>) llmOutput.get(PREDICTION_FIELD_LIST);

        if (predictions != null) {
            for (Map<String, Object> prediction : predictions) {
                String operationType = (String) prediction.get(OPERATION_TYPE);

                if (OPERATION_TYPE_CREATE.equals(operationType)) {
                    predictionFieldList.add(buildCreatePrediction(prediction, contextVariables, identifiedEntities, optionsSettings));
                } else if (OPERATION_TYPE_UPDATE.equals(operationType)) {
                    predictionFieldList.add(buildUpdatePrediction(prediction, contextVariables, identifiedEntities, optionsSettings));
                }
            }
        }

        return predictionFieldList;
    }

    /**
     * Build Create prediction object
     */
    private static ObjectNode buildCreatePrediction(
            Map<String, Object> prediction,
            List<AIContextVariable> contextVariables,
            List<Map<String, String>> identifiedEntities,
            Map<String, Object> optionsSettings) {
        ObjectNode result = OBJECT_MAPPER.createObjectNode();
        result.put(OPERATION_TYPE, OPERATION_TYPE_CREATE);

        String fieldType = (String) prediction.get(FIELD_TYPE);

        // Build field object based on type
        result.set(FIELD, buildField(prediction, fieldType, OPERATION_TYPE_CREATE, contextVariables, identifiedEntities, optionsSettings));
        result.putNull(VARIABLE);
        result.putObject(PARENT_MAP);
        result.put(INSTRUCTION, (String) prediction.get(INSTRUCTION));

        return result;
    }

    /**
     * Build Update prediction object
     * Note: LLM should provide full path for variableName (e.g., "rectangle.length" not just "length")
     */
    private static ObjectNode buildUpdatePrediction(
            Map<String, Object> prediction,
            List<AIContextVariable> contextVariables,
            List<Map<String, String>> identifiedEntities,
            Map<String, Object> optionsSettings) {
        ObjectNode result = OBJECT_MAPPER.createObjectNode();
        result.put(OPERATION_TYPE, OPERATION_TYPE_UPDATE);

        String variableName = (String) prediction.get(VARIABLE_NAME);
        String fieldType = (String) prediction.get(FIELD_TYPE);

        // Check if subfield update (variableName contains ".")
        if (variableName.contains(".")) {
            // Subfield update - build hierarchical parentMap for all levels
            String rootVarName = variableName.substring(0, variableName.indexOf("."));
            AIContextVariable rootVar = findVariableInContext(rootVarName, contextVariables);

            if (rootVar != null) {
                // Build hierarchical parent map for all levels
                String scope = rootVar.getScope();
                if (scope == null || scope.isEmpty()) {
                    scope = CURRENT;
                }
                result.set(PARENT_MAP, buildHierarchicalParentMap(variableName, rootVar, scope));
                result.put(VARIABLE, scope + "." + variableName);
            } else {
                result.putObject(PARENT_MAP);
                result.put(VARIABLE, CURRENT + "." + variableName);
            }
        } else {
            // Top-level update - get scope from context variable
            result.putObject(PARENT_MAP);
            AIContextVariable contextVar = findVariableInContext(variableName, contextVariables);
            String scope = CURRENT;
            if (contextVar != null && contextVar.getScope() != null && !contextVar.getScope().isEmpty()) {
                scope = contextVar.getScope();
            }
            result.put(VARIABLE, scope + "." + variableName);
        }

        // Build field object
        result.set(FIELD, buildField(prediction, fieldType, OPERATION_TYPE_UPDATE, contextVariables, identifiedEntities, optionsSettings));
        result.put(INSTRUCTION, (String) prediction.get(INSTRUCTION));

        // Add aiContextVariable for Solve a Problem (Platform uses this to build expectedOutputs)
        // Extract from inputVariablesTypeMap which has the correct structure with subAIContextVariables
        AIContextVariable contextVar = findVariableInContext(variableName, contextVariables);
        if (contextVar != null) {
            result.set("aiContextVariable", convertAIContextVariableToNode(contextVar));
        }

        return result;
    }

    /**
     * Build field object based on type (fully recursive for any depth and combination)
     *
     * @param operationType The operation type (Create/Update) - determines entity metadata source
     */
    /**
     * Delegate to PredictionFieldBuilder.buildField
     */
    private static ObjectNode buildField(
            Map<String, Object> prediction,
            String fieldType,
            String operationType,
            List<AIContextVariable> contextVariables,
            List<Map<String, String>> identifiedEntities,
            Map<String, Object> optionsSettings) {
        return PredictionFieldBuilder.buildField(prediction, fieldType, operationType, contextVariables, identifiedEntities, optionsSettings);
    }


    /**
     * Build hierarchical parentMap for nested field updates (e.g., student.address.city)
     * Creates entries for ALL parent levels: scope.student, scope.student.address, etc.
     *
     * @param variableName Full variable path (e.g., "student.address.city")
     * @param rootVar      Root context variable (e.g., student)
     * @param scope        Scope (e.g., "current")
     * @return ObjectNode with hierarchical parent map
     */
    /**
     * Build hierarchical parent map for nested field updates.
     * Delegates to ParentMapBuilder utility.
     */
    private static ObjectNode buildHierarchicalParentMap(String variableName, AIContextVariable rootVar, String scope) {
        return ParentMapBuilder.buildHierarchicalParentMap(variableName, rootVar, scope);
    }

    /**
     * Convert AIContextVariable to JsonNode
     */
    private static ObjectNode convertAIContextVariableToNode(AIContextVariable contextVar) {
        ObjectNode node = OBJECT_MAPPER.createObjectNode();
        node.put("name", contextVar.getName());
        node.put("fieldType", contextVar.getFieldType());
        node.put("scope", contextVar.getScope());

        // Add subAIContextVariables
        ArrayNode subVars = node.putArray("subAIContextVariables");
        if (contextVar.getSubAIContextVariables() != null) {
            for (AIContextVariable subVar : contextVar.getSubAIContextVariables()) {
                subVars.add(convertAIContextVariableToNode(subVar));
            }
        }

        // Add metaData
        if (contextVar.getMetaData() != null) {
            node.set("metaData", OBJECT_MAPPER.valueToTree(contextVar.getMetaData()));
        } else {
            node.putObject("metaData");
        }

        return node;
    }

    /**
     * Build subAIContextVariables array from entity metadata for inputVariablesTypeMap.
     * Similar to EntityInfoItemAIAssistBuilder.buildEntitySubAIContextVariables but for typeMap.
     */
    @SuppressWarnings("unchecked")
    private static void buildEntitySubAIContextVariablesForTypeMap(ArrayNode subVariables, Map<String, Object> entityMetadata) {
        List<Map<String, Object>> fields = (List<Map<String, Object>>) entityMetadata.get("fields");
        if (fields == null || fields.isEmpty()) {
            LOGGER.warn("No fields found in entity metadata for typeMap");
            return;
        }

        for (Map<String, Object> fieldDef : fields) {
            ObjectNode subVar = subVariables.addObject();
            String fieldName = (String) fieldDef.get("name");
            String fieldType = (String) fieldDef.get("fieldType");

            subVar.put("name", fieldName);
            subVar.put("fieldType", fieldType);
            subVar.put("scope", "current");
            subVar.putArray("subAIContextVariables");
            subVar.putNull("metaData");
        }
    }

    /**
     * Build entityTypeDomain structure for inputVariablesTypeMap metaData.
     * Similar to EntityInfoItemAIAssistBuilder.buildEntityInputVariableTypeMap but for metaData only.
     */
    @SuppressWarnings("unchecked")
    private static void buildEntityTypeDomainForTypeMap(ObjectNode metaDataNode, Map<String, Object> entityMetadata) {
        ObjectNode entityTypeDomainNode = metaDataNode.putObject(ENTITY_TYPE_DOMAIN);

        entityTypeDomainNode.put(ENTITY_ID, (String) entityMetadata.get(ENTITY_ID));
        entityTypeDomainNode.put(ENTITY_NAME, (String) entityMetadata.get(ENTITY_NAME));

        // Build registry
        Map<String, String> registry = (Map<String, String>) entityMetadata.get(REGISTRY);
        if (registry != null) {
            ObjectNode registryNode = entityTypeDomainNode.putObject(REGISTRY);
            registryNode.put(ECOSYSTEM_ID, registry.get(ECOSYSTEM_ID));
            registryNode.put(DOMAIN_ID, registry.get(DOMAIN_ID));

            // Use invokerId for workspace entities, catalogId for catalog entities
            if (registry.containsKey(INVOKER_ID)) {
                registryNode.put(INVOKER_ID, registry.get(INVOKER_ID));
            } else if (registry.containsKey(CATALOG_ID)) {
                registryNode.put(CATALOG_ID, registry.get(CATALOG_ID));
            }
        }
    }
}

