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

package app.krista.extensions.ai.studio_ai.evaluation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Loads, validates, and provides access to the golden test cases used by the
 * prompt evaluation framework.
 *
 * <p>The golden dataset is stored in {@code src/test/resources/evaluation/golden-dataset.json}.
 * Each entry describes one evaluation scenario: a user query, the expected Krista step type,
 * optional context variables, and the structural expectations for the Phase 1 (Analysis)
 * LLM response.</p>
 *
 * <h3>Usage</h3>
 * <pre>{@code
 * List<GoldenCase> cases = GoldenDataset.load();
 * for (GoldenCase c : cases) {
 *     System.out.println(c.id() + ": " + c.query());
 * }
 * }</pre>
 *
 * <p>This class is intentionally stateless — every call to {@link #load()} re-reads and
 * re-parses the resource file so that test isolation is guaranteed.</p>
 */
public final class GoldenDataset {

    private static final Logger LOGGER = LoggerFactory.getLogger(GoldenDataset.class);
    private static final String RESOURCE_PATH = "evaluation/golden-dataset.json";

    private GoldenDataset() {
        // utility class
    }

    // -----------------------------------------------------------------------
    // Public API
    // -----------------------------------------------------------------------

    /**
     * Loads and returns all golden test cases from the classpath resource.
     *
     * <p>Entries that cannot be parsed (missing required fields) are logged and skipped
     * so that a single malformed entry does not abort the entire evaluation run.</p>
     *
     * @return immutable list of parsed {@link GoldenCase} instances; never null, may be empty
     */
    public static List<GoldenCase> load() {
        JsonNode root = readJsonResource();
        if (root == null || !root.isArray()) {
            LOGGER.error("golden-dataset.json is missing or not a JSON array — evaluation will be empty");
            return Collections.emptyList();
        }

        List<GoldenCase> cases = new ArrayList<>();
        for (JsonNode node : root) {
            GoldenCase parsed = parseCase(node);
            if (parsed != null) {
                cases.add(parsed);
            }
        }
        LOGGER.info("Loaded {} golden test cases from {}", cases.size(), RESOURCE_PATH);
        return Collections.unmodifiableList(cases);
    }

    // -----------------------------------------------------------------------
    // Parsing helpers
    // -----------------------------------------------------------------------

    private static JsonNode readJsonResource() {
        try (InputStream is = Thread.currentThread()
                .getContextClassLoader()
                .getResourceAsStream(RESOURCE_PATH)) {
            if (is == null) {
                LOGGER.error("Resource not found on classpath: {}", RESOURCE_PATH);
                return null;
            }
            return new ObjectMapper().readTree(is);
        } catch (IOException e) {
            LOGGER.error("Failed to read {}: {}", RESOURCE_PATH, e.getMessage());
            return null;
        }
    }

    private static GoldenCase parseCase(JsonNode node) {
        String id = node.path("id").asText(null);
        if (id == null || id.isBlank()) {
            LOGGER.warn("Skipping golden case with missing 'id' field: {}", node);
            return null;
        }

        String description = node.path("description").asText("");
        String query       = node.path("query").asText(null);
        String stepType    = node.path("stepType").asText(null);

        if (query == null || stepType == null) {
            LOGGER.warn("Skipping golden case '{}': missing 'query' or 'stepType'", id);
            return null;
        }

        List<String> roles       = parseStringList(node.path("roles"));
        List<ContextVarDef> vars = parseContextVars(node.path("contextVariables"));
        ExpectedPhase1 expected  = parseExpectedPhase1(node.path("expectedPhase1"));

        return new GoldenCase(id, description, query, stepType, roles, vars, expected);
    }

    private static List<String> parseStringList(JsonNode node) {
        List<String> result = new ArrayList<>();
        if (node.isArray()) {
            for (JsonNode item : node) {
                result.add(item.asText());
            }
        }
        return Collections.unmodifiableList(result);
    }

    private static List<ContextVarDef> parseContextVars(JsonNode node) {
        List<ContextVarDef> result = new ArrayList<>();
        if (node.isArray()) {
            for (JsonNode item : node) {
                String name      = item.path("name").asText(null);
                String fieldType = item.path("fieldType").asText(null);
                if (name != null && fieldType != null) {
                    result.add(new ContextVarDef(name, fieldType));
                }
            }
        }
        return Collections.unmodifiableList(result);
    }

    private static ExpectedPhase1 parseExpectedPhase1(JsonNode node) {
        if (node.isMissingNode() || node.isNull()) {
            return new ExpectedPhase1("SUMMARY", -1, List.of(), List.of(), false);
        }

        String status         = node.path("status").asText("SUMMARY");
        int fieldCount        = node.path("fieldCount").asInt(-1);
        List<String> types    = parseStringList(node.path("fieldTypes"));
        List<String> attrs    = parseStringList(node.path("attributesInQuery"));
        boolean hasInline     = node.path("hasInlineManageInfo").asBoolean(false);

        return new ExpectedPhase1(status, fieldCount, types, attrs, hasInline);
    }

    // -----------------------------------------------------------------------
    // Nested record types
    // -----------------------------------------------------------------------

    /**
     * A single golden test case representing one evaluation scenario.
     *
     * @param id            unique identifier for cross-referencing with reports
     * @param description   human-readable description of what the case tests
     * @param query         the natural language query to submit to the LLM
     * @param stepType      Krista step type code (e.g. {@code "CST_1040"})
     * @param roles         workflow roles to include in the analysis prompt context
     * @param contextVars   context variables available to the workflow at this step
     * @param expectedPhase1 structural expectations for the Phase 1 response
     */
    public record GoldenCase(
            String id,
            String description,
            String query,
            String stepType,
            List<String> roles,
            List<ContextVarDef> contextVars,
            ExpectedPhase1 expectedPhase1
    ) {
    }

    /**
     * Defines one context variable entry in the golden dataset.
     *
     * @param name      variable name as it appears in the Krista workflow
     * @param fieldType Krista field type string (e.g. {@code "Text"}, {@code "Number"})
     */
    public record ContextVarDef(String name, String fieldType) {
    }

    /**
     * Structural expectations for a Phase 1 (Analysis) LLM response in the golden dataset.
     *
     * @param expectedStatus        the {@code status} value the response must contain
     * @param expectedFieldCount    minimum field count in {@code mainStep.fields}; {@code -1} means "any"
     * @param expectedFieldTypes    field type names that must appear in at least one field; may be empty
     * @param expectedAttributes    attribute keys that must be present on at least one field; may be empty
     * @param expectInlineManageInfo whether the response must include an {@code inlineManageInfo} block
     */
    public record ExpectedPhase1(
            String expectedStatus,
            int expectedFieldCount,
            List<String> expectedFieldTypes,
            List<String> expectedAttributes,
            boolean expectInlineManageInfo
    ) {
    }
}
