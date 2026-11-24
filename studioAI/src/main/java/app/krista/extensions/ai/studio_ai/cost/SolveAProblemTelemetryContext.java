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

package app.krista.extensions.ai.studio_ai.cost;

import app.krista.extension.executor.Invoker;
import app.krista.extensions.ai.studio_ai.constants.Constants;
import app.krista.ksdk.workspace.Workspace;
import com.fasterxml.jackson.core.type.TypeReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Immutable context captured at the entry point of a Solve A Problem extension call.
 *
 * <p>Holds all the request-level data needed to populate a {@link SolveAProblemEvent}:
 * extension-side identity (workspace, invoker), the schema-only {@code aiAssist}
 * snapshot of the request payload (no runtime values), and the CAM-side metadata
 * fields that the platform passed via the {@code Metadata} JSON catalog parameter.
 *
 * <p>The default {@code processingType} when the metadata blob is absent or does not
 * specify one is {@value #DEFAULT_PROCESSING_TYPE}.
 *
 * @param eventId          UUID generated per call; correlates the extension log with the platform log
 * @param workspaceId      from {@link Workspace#getWorkspaceId()}
 * @param workspaceName    from {@link Workspace#getWorkspaceName()}
 * @param invokerId        from {@link Invoker#getInvokerId()}
 * @param invokerName      from {@link Invoker#getInvokerName()}
 * @param aiAssist         schema-only JSON of the request payload (values stripped)
 * @param processingType   "AI Assist" or "Solve A Problem" (from metadata)
 * @param activeUser       active-user name (from metadata)
 * @param conversationId   conversation identifier (from metadata)
 * @param conversationName conversation display name (from metadata)
 * @param stepId           CAM step identifier (from metadata)
 * @param stepName         CAM step display name (from metadata)
 */
public record SolveAProblemTelemetryContext(
        String eventId,
        String workspaceId,
        String workspaceName,
        String invokerId,
        String invokerName,
        String aiAssist,
        String processingType,
        String activeUser,
        String conversationId,
        String conversationName,
        String stepId,
        String stepName,
        String input,
        boolean inputTruncated
) {

    private static final Logger LOGGER = LoggerFactory.getLogger(SolveAProblemTelemetryContext.class);

    /** Fallback processingType when the platform does not specify one. */
    public static final String DEFAULT_PROCESSING_TYPE = "Solve A Problem";

    /** Max characters of input-variable values captured into telemetry (2000 tokens x 4). */
    private static final int INPUT_MAX_CHARS = 2000 * 4;

    /**
     * Creates a builder pre-populated with a generated {@code eventId}.
     */
    public static Builder builder() {

        return new Builder();
    }

    /**
     * Fluent builder for {@link SolveAProblemTelemetryContext}.
     *
     * <p>Two convenience methods do the heavy lifting: {@link #identity(Invoker, Workspace)}
     * extracts identity strings from the platform objects, and
     * {@link #fromRequest(String, String, String, String)} parses the catalog-request inputs
     * to populate the schema-only {@code aiAssist} snapshot and the CAM metadata fields.
     */
    public static final class Builder {

        private String eventId = UUID.randomUUID().toString();
        private String workspaceId;
        private String workspaceName;
        private String invokerId;
        private String invokerName;
        private String aiAssist;
        private String processingType = DEFAULT_PROCESSING_TYPE;
        private String activeUser;
        private String conversationId;
        private String conversationName;
        private String stepId;
        private String stepName;
        private String input;
        private boolean inputTruncated;

        private Builder() {
        }

        /**
         * Extracts identity strings from the platform-supplied {@code Invoker} and
         * {@code Workspace}, tolerating any exception (the corresponding slot stays null).
         */
        public Builder identity(Invoker invoker, Workspace workspace) {

            this.workspaceId = safeGet(() -> workspace != null ? workspace.getWorkspaceId() : null, "workspaceId");
            this.workspaceName = safeGet(() -> workspace != null ? workspace.getWorkspaceName() : null, "workspaceName");
            this.invokerId = safeGet(() -> invoker != null ? invoker.getInvokerId() : null, "invokerId");
            this.invokerName = safeGet(() -> invoker != null ? invoker.getInvokerName() : null, "invokerName");
            return this;
        }

        /**
         * Populates {@code aiAssist} (schema-only) from the catalog-request inputs and
         * parses the optional {@code metadataJson} to populate the CAM-side fields.
         */
        public Builder fromRequest(String query, String inputVariables, String expectedOutputs, String metadataJson) {

            this.aiAssist = SchemaOnlyAiAssistBuilder.build(query, inputVariables, expectedOutputs);

            // Capture the actual input-variable values sent to the LLM (name -> value), truncated
            // to INPUT_MAX_CHARS. inputTruncated flags whether the stored value was cut off.
            String fullInput = InputValuesBuilder.build(inputVariables);
            if (fullInput != null && fullInput.length() > INPUT_MAX_CHARS) {
                this.input = fullInput.substring(0, INPUT_MAX_CHARS);
                this.inputTruncated = true;
            } else {
                this.input = fullInput;
                this.inputTruncated = false;
            }

            applyMetadata(MetadataParser.parse(metadataJson));
            return this;
        }

        public Builder eventId(String val) {

            if (val != null && !val.isBlank()) {
                this.eventId = val;
            }
            return this;
        }

        public SolveAProblemTelemetryContext build() {

            return new SolveAProblemTelemetryContext(
                    eventId, workspaceId, workspaceName, invokerId, invokerName,
                    aiAssist, processingType, activeUser,
                    conversationId, conversationName, stepId, stepName,
                    input, inputTruncated);
        }

        private void applyMetadata(Map<String, String> metadata) {

            if (metadata.isEmpty()) {
                return;
            }
            this.processingType = metadata.getOrDefault("processingType", DEFAULT_PROCESSING_TYPE);
            this.activeUser = metadata.get("activeUser");
            this.conversationId = metadata.get("conversationId");
            this.conversationName = metadata.get("conversationName");
            this.stepId = metadata.get("stepId");
            this.stepName = metadata.get("stepName");
        }

        @FunctionalInterface
        private interface StringSupplier {
            String get() throws Exception;
        }

        private static String safeGet(StringSupplier supplier, String fieldName) {

            try {
                return supplier.get();
            } catch (Exception e) {
                LOGGER.debug("[TELEMETRY] Could not extract {} for solve-a-problem telemetry: {}", fieldName, e.getMessage());
                return null;
            }
        }
    }

    /**
     * Parses the {@code Metadata} JSON catalog parameter into a flat {@code Map<String, String>}.
     *
     * <p>Tolerates a {@code null}, blank, or malformed input by returning an empty map; the
     * caller treats absent keys as absent telemetry attributes.
     */
    static final class MetadataParser {

        private static final Logger PARSER_LOGGER = LoggerFactory.getLogger(MetadataParser.class);

        private MetadataParser() {
        }

        static Map<String, String> parse(String metadataJson) {

            if (metadataJson == null || metadataJson.isBlank() || "null".equalsIgnoreCase(metadataJson.trim())) {
                return Map.of();
            }
            try {
                Map<String, Object> raw = Constants.LENIENT_OBJECT_MAPPER.readValue(
                        metadataJson, new TypeReference<Map<String, Object>>() {
                        });
                Map<String, String> result = new HashMap<>();
                for (Map.Entry<String, Object> entry : raw.entrySet()) {
                    if (entry.getValue() != null) {
                        result.put(entry.getKey(), entry.getValue().toString());
                    }
                }
                return result;
            } catch (Exception e) {
                PARSER_LOGGER.warn("[TELEMETRY] Could not parse Metadata JSON for solve-a-problem telemetry: {}", e.getMessage());
                return Map.of();
            }
        }
    }

    /**
     * Builds a schema-only JSON snapshot of a Solve A Problem request — variable names,
     * scopes, types, and expected-output instructions, but never the runtime values.
     *
     * <p>This mirrors the {@code aiAssist} attribute that the Krista platform logs (which
     * also serialises only the configuration, never the resolved values), while keeping
     * the SigNoz attribute small and predictable in size regardless of input volume.
     */
    static final class SchemaOnlyAiAssistBuilder {

        private static final Logger BUILDER_LOGGER = LoggerFactory.getLogger(SchemaOnlyAiAssistBuilder.class);

        private SchemaOnlyAiAssistBuilder() {
        }

        static String build(String query, String inputVariables, String expectedOutputs) {

            try {
                Map<String, Object> snapshot = new HashMap<>();
                snapshot.put("query", query != null ? query : "");
                snapshot.put("inputVariables", stripValues(inputVariables));
                snapshot.put("expectedOutputs", parseList(expectedOutputs));
                return Constants.LENIENT_OBJECT_MAPPER.writeValueAsString(snapshot);
            } catch (Exception e) {
                BUILDER_LOGGER.warn("[TELEMETRY] Could not build schema-only aiAssist snapshot: {}", e.getMessage());
                return "{}";
            }
        }

        private static List<Map<String, Object>> stripValues(String inputVariablesJson) {

            List<Map<String, Object>> raw = parseList(inputVariablesJson);
            for (Map<String, Object> entry : raw) {
                entry.remove("value");
            }
            return raw;
        }

        private static List<Map<String, Object>> parseList(String json) {

            if (json == null || json.isBlank() || "null".equalsIgnoreCase(json.trim())) {
                return List.of();
            }
            try {
                return Constants.LENIENT_OBJECT_MAPPER.readValue(json, new TypeReference<List<Map<String, Object>>>() {
                });
            } catch (Exception e) {
                BUILDER_LOGGER.debug("[TELEMETRY] Could not parse JSON list for schema snapshot: {}", e.getMessage());
                return List.of();
            }
        }
    }

    /**
     * Builds a JSON object of the actual input-variable values sent to the LLM — a
     * {@code name -> value} map matching what {@code SolveAProblemService} logs as
     * "Input Variables". Unlike {@code aiAssist}, this keeps the runtime values.
     */
    static final class InputValuesBuilder {

        private static final Logger BUILDER_LOGGER = LoggerFactory.getLogger(InputValuesBuilder.class);

        private InputValuesBuilder() {
        }

        @SuppressWarnings("unchecked")
        static String build(String inputVariablesJson) {

            try {
                List<Map<String, Object>> raw = SchemaOnlyAiAssistBuilder.parseList(inputVariablesJson);
                Map<String, Object> values = new LinkedHashMap<>();
                for (Map<String, Object> entry : raw) {
                    Object acv = entry.get("aiContextVariable");
                    Object name = (acv instanceof Map) ? ((Map<String, Object>) acv).get("name") : null;
                    if (name != null && !name.toString().isBlank()) {
                        values.put(name.toString(), entry.get("value"));
                    }
                }
                return Constants.LENIENT_OBJECT_MAPPER.writeValueAsString(values);
            } catch (Exception e) {
                BUILDER_LOGGER.debug("[TELEMETRY] Could not build input-values snapshot: {}", e.getMessage());
                return null;
            }
        }
    }
}
