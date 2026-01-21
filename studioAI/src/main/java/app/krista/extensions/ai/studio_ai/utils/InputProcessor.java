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

package app.krista.extensions.ai.studio_ai.utils;

import app.krista.extensions.ai.studio_ai.constants.Constants;
import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.dto.ExpectedOutput;
import app.krista.extensions.ai.studio_ai.dto.InputVariable;
import app.krista.ksdk.files.FileRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.ZoneId;
import java.util.*;

import static app.krista.extensions.ai.studio_ai.constants.Constants.*;

@SuppressWarnings("unchecked")
public class InputProcessor {

    private static final Logger LOGGER = LoggerFactory.getLogger(InputProcessor.class);

    private static final Set<String> SIMPLE_DATE_TYPES = Set.of("date", "time");
    private static final Set<String> RANGE_TYPES = Set.of("daterange", "datetimerange");
    private static final Set<String> ENTITY_TYPES = Set.of("entity", "entityreference");
    private final ImageProcessor imageProcessor;

    /**
     * Creates an InputProcessor with model-specific token limits.
     *
     * @param fileRepository the file repository for accessing files
     * @param llmType        the LLM type (OPENAI or CLAUDE) to determine token limits
     */
    public InputProcessor(FileRepository fileRepository, String llmType) {
        this.imageProcessor = new ImageProcessor(fileRepository, llmType);
    }

    /**
     * Returns a read-only view of the Base64 file map.
     */
    public List<Map<String, String>> getBase64FileMap() {
        return imageProcessor.getBase64FileMap();
    }

    /**
     * Returns a read-only view of the ignored file map.
     */
    public Map<String, String> getIgnoredFileMap() {
        return imageProcessor.getIgnoredFileMap();
    }


    /**
     * Converts input variables to a map, formatting values based on their types.
     * Handles dates, files, images, entities, and complex data structures.
     * Sets the total token count for image processing optimization.
     *
     * @param inputVariables list of input variables to process
     * @param inputToken     estimated token count for the input
     * @return a map of variable names to formatted values
     */
    public Map<String, Object> buildInputVariableMap(List<InputVariable> inputVariables, long inputToken) {
        Map<String, Object> map = new HashMap<>();
        imageProcessor.setTotalTokens(inputToken);
        for (InputVariable iv : inputVariables) {
            if (iv.getAiContextVariable() != null && iv.getValue() != null) {
                Object formatted = formatInputVariableValue(iv.getAiContextVariable(), iv.getValue(), DEFAULT_ZONE, iv.getAiContextVariable().getName());
                map.put(iv.getAiContextVariable().getName(), formatted);
            }
        }
        return map;
    }

    /**
     * Formats an input variable value based on its field type.
     * Supports dates, date ranges, lists, tables, multi-fields, entities, files, and camera inputs.
     * Falls back to the original value if formatting fails.
     *
     * @param contextVar the AI context variable containing type information
     * @param value      the value to format
     * @param zoneId     the timezone for date formatting
     * @param path       the path identifier for logging and tracking
     * @return the formatted value, or the original value if formatting fails
     */
    public Object formatInputVariableValue(AIContextVariable contextVar, Object value, ZoneId zoneId, String path) {
        if (value == null || contextVar == null) return null;

        String type = Optional.ofNullable(contextVar.getFieldType()).orElse("").toLowerCase();
        ZoneId effectiveZoneId = Optional.ofNullable(zoneId).orElse(ZoneId.of("UTC"));
        try {
            return switch (type) {
                case String t when SIMPLE_DATE_TYPES.contains(t) -> DateUtils.formatFromEpoch(value, effectiveZoneId);
                case String t when RANGE_TYPES.contains(t) -> DateUtils.formatRange(asMap(value), effectiveZoneId);
                case LIST -> formatList(contextVar, asList(value), effectiveZoneId, path);
                case TABLE -> formatTable(contextVar, value, effectiveZoneId, path);
                case MULTI_FIELD -> formatMultiField(contextVar, asMap(value), effectiveZoneId, path);
                case String t when ENTITY_TYPES.contains(t) ->
                        formatEntity(asMap(value), contextVar, effectiveZoneId, path);
                case FILE -> imageProcessor.processFiles(value, path);
                case CAMERA -> imageProcessor.processCamera(value, path);
                default -> value;
            };
        } catch (Exception e) {
            LOGGER.warn("Failed to format value for {}: {}", contextVar, e.getMessage());
            return value;
        }
    }

    /**
     * Converts date strings in LLM output to epoch milliseconds based on expected output types.
     * Processes output variables and converts dates, date ranges, and nested date fields.
     *
     * @param llmResponseJson the JSON response from the LLM
     * @param expectedOutputs list of expected output specifications with type information
     * @param zoneId          the timezone for date parsing
     * @return the modified JSON with dates converted to epoch milliseconds
     */
    public String convertLlmOutputDatesToEpochs(String llmResponseJson, List<ExpectedOutput> expectedOutputs, ZoneId zoneId) {
        if (llmResponseJson == null || llmResponseJson.isBlank() || expectedOutputs == null) return llmResponseJson;

        ZoneId effectiveZoneId = Optional.ofNullable(zoneId).orElse(ZoneId.of("UTC"));
        try {
            Map<String, Object> inputRoot = Constants.OBJECT_MAPPER.readValue(llmResponseJson, new TypeReference<>() {
            });
            List<?> inputOutputVars = inputRoot.get("outputVariables") instanceof List<?> list ? list : List.of();

            Map<String, Map<String, Object>> inputVarMap = new HashMap<>();
            for (Object input : inputOutputVars) {
                if (input instanceof Map<?, ?> map) {
                    Map<String, Object> varMap = asMap(map);
                    String name = String.valueOf(varMap.get("name"));
                    if (!name.isBlank()) {
                        inputVarMap.put(name, varMap);
                    }
                }
            }

            List<Map<String, Object>> newOutputVars = new ArrayList<>();
            int successCount = 0;

            for (ExpectedOutput eo : expectedOutputs) {
                AIContextVariable contextVar = eo.getAiContextVariable();
                if (contextVar == null || contextVar.getName() == null) continue;

                String varName = contextVar.getName();
                Map<String, Object> inputVar = inputVarMap.getOrDefault(varName, Map.of());
                Object value = inputVar.getOrDefault(VALUE, null);
                String type = Optional.ofNullable(contextVar.getFieldType()).orElse("").toLowerCase();
                Object computedValue;
                switch (type) {
                    case LIST -> computedValue = processList(contextVar, asList(value), zoneId);
                    case MULTI_FIELD -> computedValue = processMultiField(contextVar, asMap(value), zoneId);
                    case String t when ENTITY_TYPES.contains(t) ->
                            computedValue = processEntity(contextVar, asMap(value), zoneId);
                    case String t when SIMPLE_DATE_TYPES.contains(t) && value instanceof String strVal -> {
                        Long epoch = DateUtils.parseToEpochMillis(strVal, effectiveZoneId);
                        computedValue = epoch != null ? epoch : value;
                    }
                    case String t when RANGE_TYPES.contains(t) && value instanceof Map<?, ?> rangeMap ->
                            computedValue = Map.of(
                                    FROM, DateUtils.parseToEpochMillis((String) rangeMap.get(FROM), effectiveZoneId),
                                    TO, DateUtils.parseToEpochMillis((String) rangeMap.get(TO), effectiveZoneId)
                            );
                    case TABLE -> computedValue = processTable(contextVar, value, zoneId);
                    default -> computedValue = value;
                }

                newOutputVars.add(Map.of(
                        "name", varName,
                        "type", contextVar.getFieldType(),
                        VALUE, computedValue
                ));
                successCount++;
            }

            double baseConfidence = Optional.ofNullable(inputRoot.get("confidenceScore"))
                    .map(Object::toString)
                    .map(Double::parseDouble)
                    .orElse(0.0);
            double adjusted = (expectedOutputs.isEmpty()) ? 0 : Math.round(baseConfidence * ((double) successCount / expectedOutputs.size()));

            inputRoot.put("outputVariables", newOutputVars);
            inputRoot.put("confidenceScore", adjusted);

            return Constants.OBJECT_MAPPER.writeValueAsString(inputRoot);

        } catch (Exception e) {
            LOGGER.warn("Failed to convert dates in LLM response: {}", e.getMessage());
            return llmResponseJson;
        }
    }

    private List<Object> formatList(AIContextVariable contextVar, List<Object> list, ZoneId zoneId, String path) {
        List<AIContextVariable> subVars = contextVar.getSubAIContextVariables();
        AIContextVariable itemVar = (subVars != null && !subVars.isEmpty())
                ? subVars.getFirst()
                : new AIContextVariable("", "text");
        return list.stream().map(item -> formatInputVariableValue(itemVar, item, zoneId, path + "-" + itemVar.getFieldType())).toList();
    }

    private List<Object> formatTable(AIContextVariable contextVar, Object value, ZoneId zoneId, String path) {
        List<Object> objects = extractRows(value);
        List<AIContextVariable> subVars = contextVar.getSubAIContextVariables();
        if (subVars == null || subVars.isEmpty()) {
            LOGGER.warn("No subAIContextVariables defined for Table {}, using default text type", contextVar.getName());
            return formatList(new AIContextVariable("", "List", Collections.singletonList(new AIContextVariable("", "text"))), objects, zoneId, path);
        }
        return formatList(subVars.getFirst(), objects, zoneId, path);
    }


    private Map<String, Object> formatMultiField(AIContextVariable contextVar, Map<String, Object> map, ZoneId zoneId, String path) {
        // If no subAIContextVariables defined, return the original map (preserve input data)
        if (contextVar.getSubAIContextVariables() == null || contextVar.getSubAIContextVariables().isEmpty()) {
            LOGGER.debug("No subAIContextVariables defined for {}, preserving original data", contextVar.getName());
            return map;
        }

        Map<String, Object> result = new HashMap<>();
        contextVar.getSubAIContextVariables().forEach(subVar ->
                result.put(subVar.getName(), formatInputVariableValue(subVar, map.get(subVar.getName()), zoneId, path + "-" + subVar.getName()))
        );
        return result;
    }

    private Object formatEntity(Map<String, Object> map, AIContextVariable contextVar, ZoneId zoneId, String path) {
        // If no subAIContextVariables defined, return the original map directly (preserve input data)
        if (contextVar.getSubAIContextVariables() == null || contextVar.getSubAIContextVariables().isEmpty()) {
            LOGGER.debug("No subAIContextVariables defined for entity {}, preserving original data", contextVar.getName());
            // If input has "fields" wrapper, unwrap it
            if (map.get(FIELDS) instanceof Map<?, ?> fieldsMap) {
                return asMap(fieldsMap);
            }
            // Otherwise return as-is
            return map;
        }

        // If input has "fields" wrapper, format the inner fields and return directly
        if (map.get(FIELDS) instanceof Map<?, ?> fieldsMap) {
            return formatMultiField(contextVar, asMap(fieldsMap), zoneId, path);
        }
        return formatMultiField(contextVar, map, zoneId, path);
    }

    private List<Object> processList(AIContextVariable contextVar, List<Object> list, ZoneId zoneId) {
        List<AIContextVariable> subVars = contextVar.getSubAIContextVariables();
        AIContextVariable itemVar = (subVars != null && !subVars.isEmpty())
                ? subVars.getFirst()
                : new AIContextVariable("", "text");
        return list.stream().map(item -> processSingleValue(itemVar, item, zoneId)).toList();
    }

    private Object processSingleValue(AIContextVariable contextVar, Object value, ZoneId zoneId) {
        String type = Optional.ofNullable(contextVar.getFieldType()).orElse("").toLowerCase();
        if (SIMPLE_DATE_TYPES.contains(type) && value instanceof String strVal) {
            Long epoch = DateUtils.parseToEpochMillis(strVal, zoneId);
            return epoch != null ? epoch : value;
        }
        if (RANGE_TYPES.contains(type) && value instanceof Map<?, ?> rangeMap) {
            return Map.of(
                    FROM, DateUtils.parseToEpochMillis((String) rangeMap.get(FROM), zoneId),
                    TO, DateUtils.parseToEpochMillis((String) rangeMap.get(TO), zoneId)
            );
        }
        switch (type) {
            case MULTI_FIELD -> {
                return processMultiField(contextVar, asMap(value), zoneId);
            }
            case LIST -> {
                return processList(contextVar, asList(value), zoneId);
            }
            case TABLE -> {
                return processTable(contextVar, value, zoneId);
            }
        }
        if (ENTITY_TYPES.contains(type)) {
            return processEntity(contextVar, asMap(value), zoneId);
        }
        return value;
    }

    private Map<String, Object> processMultiField(AIContextVariable contextVar, Map<String, Object> map, ZoneId zoneId) {
        Map<String, Object> result = new HashMap<>();
        for (AIContextVariable subVar : contextVar.getSubAIContextVariables()) {
            result.put(subVar.getName(), processSingleValue(subVar, map.get(subVar.getName()), zoneId));
        }
        return result;
    }

    private List<Object> processTable(AIContextVariable contextVar, Object value, ZoneId zoneId) {
        return extractRows(value).stream()
                .map(row -> row instanceof Map<?, ?> map ? processMultiField(contextVar, asMap(map), zoneId) : row)
                .toList();
    }

    private Map<String, Object> processEntity(AIContextVariable contextVar, Map<String, Object> map, ZoneId zoneId) {
        LOGGER.info("Processing entity: {}", map);

        // If no subAIContextVariables defined, return the original map directly (preserve LLM output)
        if (contextVar.getSubAIContextVariables() == null || contextVar.getSubAIContextVariables().isEmpty()) {
            LOGGER.debug("No subAIContextVariables defined for entity {}, preserving original data", contextVar.getName());
            // If LLM returned data with "fields" wrapper, unwrap it
            if (map.get(FIELDS) instanceof Map<?, ?> fieldsMap) {
                return asMap(fieldsMap);
            }
            // Otherwise return as-is
            return map;
        }

        // If LLM returned data with "fields" wrapper, process the inner fields and return directly
        if (map.get(FIELDS) instanceof Map<?, ?> fieldsMap) {
            return processMultiField(contextVar, asMap(fieldsMap), zoneId);
        }

        // If LLM returned data directly (without "fields" wrapper), process and return directly
        return processMultiField(contextVar, map, zoneId);
    }

    private Map<String, Object> asMap(Object value) {
        return (value instanceof Map<?, ?> map) ? new HashMap<>((Map<String, Object>) map) : new HashMap<>();
    }

    private List<Object> asList(Object value) {
        return (value instanceof List<?> list) ? new ArrayList<>(list) : new ArrayList<>();
    }


    private List<Object> extractRows(Object value) {
        if (value instanceof List<?> list) return new ArrayList<>(list);
        if (value instanceof Map<?, ?> map && map.get("rows") instanceof List<?> rows) return asList(rows);
        return List.of();
    }
}
