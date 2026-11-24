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

package app.krista.extensions.ai.studio_ai.regression;

import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Reusable structural-assertion library for LLM output validation.
 *
 * <p><strong>Design principle:</strong> every assertion here tests <em>structure</em>,
 * never exact wording. LLM outputs are inherently non-deterministic; asserting on
 * JSON shape and field semantics is stable across model versions. Asserting on
 * exact message text is not.</p>
 *
 * <h3>Analysis Phase (Phase 1) assertions</h3>
 * <p>The analysis phase produces one of three response shapes:</p>
 * <ul>
 *   <li>{@code QUESTION / USER} — needs clarification from the workflow author</li>
 *   <li>{@code QUESTION / SYSTEM} — needs system data (entity metadata, requests)</li>
 *   <li>{@code SUMMARY} — ready for user confirmation; contains a {@code mainStep}</li>
 *   <li>{@code CONFIRMED} — user confirmed; ready for Phase 2 generation</li>
 * </ul>
 *
 * <h3>Generation Phase (Phase 2) assertions</h3>
 * <p>The generation phase produces step-type-specific JSON. Common structural invariants:</p>
 * <ul>
 *   <li>Top-level response is a JSON object</li>
 *   <li>Required keys are present (varies by step type)</li>
 *   <li>Variable arrays contain objects with {@code name} and {@code dataType} fields</li>
 *   <li>Entity variables contain additional {@code entityName} / {@code entityId} fields</li>
 *   <li>Field attributes ({@code allowPast}, {@code minValue}, etc.) are present when requested</li>
 * </ul>
 */
public final class StructuralAssertions {

    private static final Logger LOGGER = LoggerFactory.getLogger(StructuralAssertions.class);

    private StructuralAssertions() {
        // utility class
    }

    // -----------------------------------------------------------------------
    // Analysis Phase assertions
    // -----------------------------------------------------------------------

    /**
     * Asserts that an analysis response is valid JSON and contains a {@code status} field
     * with an accepted value.
     *
     * @param node         the parsed analysis response
     * @param testLabel    short description for failure messages
     */
    public static void assertAnalysisResponseShape(JsonNode node, String testLabel) {
        assertNotNull(node, testLabel + ": response node is null");
        assertTrue(node.isObject(), testLabel + ": top-level response must be a JSON object");
        assertTrue(node.has("status"),
                testLabel + ": analysis response must contain 'status' field");

        String status = node.get("status").asText();
        Set<String> validStatuses = Set.of("QUESTION", "SUMMARY", "CONFIRMED");
        assertTrue(validStatuses.contains(status),
                testLabel + ": 'status' must be one of " + validStatuses + " but was '" + status + "'");

        LOGGER.debug("{}: analysis response status = {}", testLabel, status);
    }

    /**
     * Asserts that an analysis response has status {@code SUMMARY} and contains a
     * non-null {@code mainStep} node.
     *
     * @param node      the parsed analysis response
     * @param testLabel short description for failure messages
     */
    public static void assertSummaryResponse(JsonNode node, String testLabel) {
        assertAnalysisResponseShape(node, testLabel);
        assertEquals("SUMMARY", node.get("status").asText(),
                testLabel + ": expected SUMMARY status");
        assertTrue(node.has("mainStep"),
                testLabel + ": SUMMARY response must contain 'mainStep'");
        assertFalse(node.get("mainStep").isNull(),
                testLabel + ": 'mainStep' must not be null");
    }

    /**
     * Asserts that an analysis response has status {@code CONFIRMED}.
     * CONFIRMED is the terminal analysis state that triggers Phase 2.
     *
     * @param node      the parsed analysis response
     * @param testLabel short description for failure messages
     */
    public static void assertConfirmedResponse(JsonNode node, String testLabel) {
        assertAnalysisResponseShape(node, testLabel);
        assertEquals("CONFIRMED", node.get("status").asText(),
                testLabel + ": expected CONFIRMED status");
    }

    /**
     * Asserts that an analysis response has status {@code QUESTION} with a
     * {@code questionType} of {@code USER}.
     *
     * @param node      the parsed analysis response
     * @param testLabel short description for failure messages
     */
    public static void assertUserQuestion(JsonNode node, String testLabel) {
        assertAnalysisResponseShape(node, testLabel);
        assertEquals("QUESTION", node.get("status").asText(),
                testLabel + ": expected QUESTION status");
        assertTrue(node.has("questionType"),
                testLabel + ": QUESTION response must contain 'questionType'");
        assertEquals("USER", node.get("questionType").asText(),
                testLabel + ": expected questionType USER");
        assertTrue(node.has("question"),
                testLabel + ": USER QUESTION response must contain 'question' field");
        assertFalse(node.get("question").asText().isBlank(),
                testLabel + ": 'question' must not be blank");
    }

    /**
     * Asserts that an analysis response is either a valid SUMMARY or a USER QUESTION.
     * Used in scenarios where the LLM may legitimately produce either outcome.
     *
     * @param node      the parsed analysis response
     * @param testLabel short description for failure messages
     */
    public static void assertSummaryOrUserQuestion(JsonNode node, String testLabel) {
        assertAnalysisResponseShape(node, testLabel);
        String status = node.get("status").asText();
        assertTrue("SUMMARY".equals(status) || "QUESTION".equals(status),
                testLabel + ": expected SUMMARY or QUESTION but got '" + status + "'");
        if ("QUESTION".equals(status)) {
            assertEquals("USER", node.get("questionType").asText(),
                    testLabel + ": if QUESTION, questionType must be USER");
        }
    }

    /**
     * Asserts that an analysis response contains an {@code inlineManageInfo} block
     * with {@code needed = true} and a non-blank {@code query} field.
     *
     * <p>The {@code operationType} field is produced by some step-type analysis prompts
     * but is not part of the universal Phase 1 schema. When present it must be a known
     * value; when absent the assertion does not fail.</p>
     *
     * @param node      the parsed analysis response
     * @param testLabel short description for failure messages
     */
    public static void assertInlineManageInfoPresent(JsonNode node, String testLabel) {
        assertTrue(node.has("inlineManageInfo"),
                testLabel + ": expected 'inlineManageInfo' block in response");
        JsonNode inline = node.get("inlineManageInfo");
        assertTrue(inline.has("needed"),
                testLabel + ": inlineManageInfo must have 'needed' field");
        assertTrue(inline.get("needed").asBoolean(),
                testLabel + ": inlineManageInfo.needed must be true");
        assertTrue(inline.has("query"),
                testLabel + ": inlineManageInfo must have 'query' field");

        // operationType is produced by some analysis prompts but not all;
        // validate it only when it is actually present in the response.
        if (inline.has("operationType")) {
            String operationType = inline.get("operationType").asText();
            Set<String> validTypes = Set.of("FIELD_CONTEXT", "AI_ASSIST");
            assertTrue(validTypes.contains(operationType),
                    testLabel + ": inlineManageInfo.operationType must be one of " + validTypes
                            + " but was '" + operationType + "'");
        }
    }

    // -----------------------------------------------------------------------
    // Generation Phase assertions — common
    // -----------------------------------------------------------------------

    /**
     * Asserts that a generation response is a non-null JSON object.
     * The most basic shape invariant; all Phase 2 outputs must satisfy this.
     *
     * @param node      the parsed generation response
     * @param testLabel short description for failure messages
     */
    public static void assertGenerationResponseIsObject(JsonNode node, String testLabel) {
        assertNotNull(node, testLabel + ": generation response is null");
        assertTrue(node.isObject(),
                testLabel + ": generation response must be a JSON object");
    }

    /**
     * Asserts that a generation response contains all specified top-level keys.
     *
     * @param node         the parsed generation response
     * @param testLabel    short description for failure messages
     * @param requiredKeys the keys that must be present
     */
    public static void assertRequiredKeys(JsonNode node, String testLabel, String... requiredKeys) {
        assertGenerationResponseIsObject(node, testLabel);
        for (String key : requiredKeys) {
            assertTrue(node.has(key),
                    testLabel + ": generation response missing required key '" + key + "'");
        }
    }

    /**
     * Asserts that a {@code variables} array inside a generation response is present,
     * is an array, and each entry has at least {@code name} and {@code dataType} fields.
     *
     * @param node      the parsed generation response (the object that contains "variables")
     * @param testLabel short description for failure messages
     */
    public static void assertVariablesArray(JsonNode node, String testLabel) {
        assertTrue(node.has("variables"),
                testLabel + ": generation response missing 'variables' array");
        JsonNode vars = node.get("variables");
        assertTrue(vars.isArray(),
                testLabel + ": 'variables' must be a JSON array");

        for (int i = 0; i < vars.size(); i++) {
            JsonNode v = vars.get(i);
            assertTrue(v.has("name"),
                    testLabel + ": variable[" + i + "] missing 'name' field");
            assertTrue(v.has("dataType"),
                    testLabel + ": variable[" + i + "] missing 'dataType' field");
            assertFalse(v.get("dataType").asText().isBlank(),
                    testLabel + ": variable[" + i + "] 'dataType' must not be blank");
        }
    }

    /**
     * Asserts that a {@code variables} array is non-empty.
     * Useful when the test query explicitly requests one or more variables.
     *
     * @param node      the parsed generation response
     * @param testLabel short description for failure messages
     */
    public static void assertVariablesNonEmpty(JsonNode node, String testLabel) {
        assertVariablesArray(node, testLabel);
        assertFalse(node.get("variables").isEmpty(),
                testLabel + ": 'variables' array must not be empty");
    }

    /**
     * Asserts that the variables array contains at least one entry whose
     * {@code dataType} matches the expected type.
     *
     * <p>The comparison is case-insensitive and whitespace-normalised. This handles
     * field type names that may appear with or without internal spaces in the LLM
     * output (e.g. {@code "PickOne"} vs {@code "Pick One"}, {@code "DateRange"} vs
     * {@code "Date range"}).</p>
     *
     * @param node             the parsed generation response
     * @param testLabel        short description for failure messages
     * @param expectedDataType the data type to look for (e.g. "Text", "Number", "Pick One")
     */
    public static void assertVariableDataTypePresent(JsonNode node, String testLabel, String expectedDataType) {
        assertVariablesArray(node, testLabel);
        JsonNode vars = node.get("variables");
        String normalizedExpected = expectedDataType.toLowerCase().replaceAll("\\s+", "");
        boolean found = false;
        for (JsonNode v : vars) {
            String actual = v.get("dataType").asText().toLowerCase().replaceAll("\\s+", "");
            if (normalizedExpected.equals(actual)) {
                found = true;
                break;
            }
        }
        assertTrue(found,
                testLabel + ": no variable with dataType='" + expectedDataType + "' found in variables array");
    }

    // -----------------------------------------------------------------------
    // Field attribute assertions
    // -----------------------------------------------------------------------

    /**
     * Asserts that at least one variable in the {@code variables} array has a
     * specific attribute key set in its {@code attributes} object.
     *
     * <p>The attribute node may be present directly on the variable object
     * or nested under an {@code attributes} key. Both layouts are checked.</p>
     *
     * @param node          the parsed generation response containing "variables"
     * @param testLabel     short description for failure messages
     * @param attributeName the attribute key to look for (e.g. {@code allowPast})
     */
    public static void assertAttributePresentOnAnyVariable(JsonNode node, String testLabel, String attributeName) {
        assertVariablesArray(node, testLabel);
        JsonNode vars = node.get("variables");
        boolean found = false;
        for (JsonNode v : vars) {
            if (v.has(attributeName)) {
                found = true;
                break;
            }
            if (v.has("attributes") && v.get("attributes").has(attributeName)) {
                found = true;
                break;
            }
        }
        assertTrue(found,
                testLabel + ": attribute '" + attributeName + "' not found on any variable");
    }

    // -----------------------------------------------------------------------
    // Entity field assertions
    // -----------------------------------------------------------------------

    /**
     * Asserts that at least one variable in the response has fieldType / dataType
     * equal to {@code Entity} (case-insensitive) and carries an {@code entityName} field.
     *
     * @param node      the parsed generation response
     * @param testLabel short description for failure messages
     */
    public static void assertEntityVariablePresent(JsonNode node, String testLabel) {
        assertVariablesArray(node, testLabel);
        JsonNode vars = node.get("variables");
        boolean found = false;
        for (JsonNode v : vars) {
            String dt = v.path("dataType").asText("");
            String ft = v.path("fieldType").asText("");
            if ("entity".equalsIgnoreCase(dt) || "entity".equalsIgnoreCase(ft)) {
                assertTrue(v.has("entityName") || v.has("name"),
                        testLabel + ": Entity variable must have an entityName or name field");
                found = true;
                break;
            }
        }
        assertTrue(found,
                testLabel + ": no variable with dataType/fieldType 'Entity' found");
    }

    // -----------------------------------------------------------------------
    // ManageInfo-specific assertions
    // -----------------------------------------------------------------------

    /**
     * Asserts that a ManageInfo generation response has a non-empty {@code infoItems} array
     * and that each item has at minimum a {@code fieldType} (or {@code dataType}) field.
     *
     * @param node      the parsed ManageInfo generation response
     * @param testLabel short description for failure messages
     */
    public static void assertManageInfoItems(JsonNode node, String testLabel) {
        assertGenerationResponseIsObject(node, testLabel);
        assertTrue(node.has("infoItems"),
                testLabel + ": ManageInfo response missing 'infoItems' key");
        JsonNode items = node.get("infoItems");
        assertTrue(items.isArray(),
                testLabel + ": 'infoItems' must be a JSON array");
        assertFalse(items.isEmpty(),
                testLabel + ": 'infoItems' must not be empty");

        for (int i = 0; i < items.size(); i++) {
            JsonNode item = items.get(i);
            boolean hasType = item.has("fieldType") || item.has("dataType");
            assertTrue(hasType,
                    testLabel + ": infoItem[" + i + "] must have 'fieldType' or 'dataType' field");
        }
    }

    /**
     * Asserts that a ManageInfo generation response contains an infoItem whose
     * {@code operationType} matches the expected value (case-insensitive).
     *
     * @param node             the parsed ManageInfo generation response
     * @param testLabel        short description for failure messages
     * @param expectedOpType   e.g. {@code "CREATE"}, {@code "AI_ASSIST"}, {@code "FIELD_CONTEXT"}
     */
    public static void assertManageInfoOperationTypePresent(JsonNode node, String testLabel, String expectedOpType) {
        assertManageInfoItems(node, testLabel);
        JsonNode items = node.get("infoItems");
        boolean found = false;
        for (JsonNode item : items) {
            if (expectedOpType.equalsIgnoreCase(item.path("operationType").asText())) {
                found = true;
                break;
            }
        }
        assertTrue(found,
                testLabel + ": no infoItem with operationType='" + expectedOpType + "' found");
    }

    // -----------------------------------------------------------------------
    // Ask A Person / Inform A Person assertions
    // -----------------------------------------------------------------------

    /**
     * Asserts that an Ask A Person or Inform A Person generation response has
     * the required top-level keys: {@code variables}, {@code message}, {@code roles},
     * {@code paths}, and {@code title}.
     *
     * @param node      the parsed generation response
     * @param testLabel short description for failure messages
     */
    public static void assertAskAPersonShape(JsonNode node, String testLabel) {
        assertRequiredKeys(node, testLabel, "variables", "message", "roles", "paths", "title");
        assertTrue(node.get("paths").isArray(),
                testLabel + ": 'paths' must be a JSON array");
        assertFalse(node.get("title").asText().isBlank(),
                testLabel + ": 'title' must not be blank");
    }

    /**
     * Asserts that an Inform A Person generation response has the required top-level
     * keys: {@code message}, {@code roles}, and {@code title}.
     *
     * @param node      the parsed generation response
     * @param testLabel short description for failure messages
     */
    public static void assertInformAPersonShape(JsonNode node, String testLabel) {
        assertRequiredKeys(node, testLabel, "message", "roles", "title");
        assertFalse(node.get("title").asText().isBlank(),
                testLabel + ": 'title' must not be blank");
        assertFalse(node.get("message").asText().isBlank(),
                testLabel + ": 'message' must not be blank");
    }

    // -----------------------------------------------------------------------
    // Make A Decision / Loop assertions
    // -----------------------------------------------------------------------

    /**
     * Asserts that a Make A Decision generation response has the expected structure.
     *
     * <p>The Make A Decision prompt produces one of three JSON shapes:</p>
     * <ul>
     *   <li>{@code condition} — a formula/logical expression (condition-based)</li>
     *   <li>{@code pathVariable} + {@code paths} — switch-case routing by variable value</li>
     *   <li>{@code pathBasedOnValuePresent} — data-presence routing</li>
     * </ul>
     * <p>All three shapes also include a {@code title} field.</p>
     *
     * @param node      the parsed generation response
     * @param testLabel short description for failure messages
     */
    public static void assertMakeADecisionShape(JsonNode node, String testLabel) {
        assertGenerationResponseIsObject(node, testLabel);
        boolean hasDecisionKey = node.has("condition")
                || node.has("pathVariable")
                || node.has("paths")
                || node.has("pathBasedOnValuePresent")
                || node.has("conditions")
                || node.has("branches");
        assertTrue(hasDecisionKey,
                testLabel + ": Make A Decision response must contain 'condition', 'pathVariable',"
                        + " 'paths', 'pathBasedOnValuePresent', 'conditions', or 'branches'");
    }

    /**
     * Asserts that a Loop generation response has the expected structure.
     *
     * <p>The Loop prompt produces one of two JSON shapes:</p>
     * <ul>
     *   <li>{@code listVariable} — iterates over a List-typed context variable</li>
     *   <li>{@code condition} + {@code maxLoopCount} — condition-based loop with iteration cap</li>
     * </ul>
     * <p>Both shapes also include a {@code title} field.</p>
     *
     * @param node      the parsed generation response
     * @param testLabel short description for failure messages
     */
    public static void assertLoopShape(JsonNode node, String testLabel) {
        assertGenerationResponseIsObject(node, testLabel);
        boolean hasLoopKey = node.has("listVariable")
                || node.has("condition")
                || node.has("loopVariable")
                || node.has("collection")
                || node.has("iterateOver")
                || node.has("variables");
        assertTrue(hasLoopKey,
                testLabel + ": Loop response must contain a loop-iteration field"
                        + " ('listVariable', 'condition', 'loopVariable', 'collection', 'iterateOver', or 'variables')");
    }

    // -----------------------------------------------------------------------
    // Ask A System / System Trigger assertions
    // -----------------------------------------------------------------------

    /**
     * Asserts that an Ask A System generation response has the expected structure.
     *
     * <p>The Ask A System prompt produces one of two outcomes:</p>
     * <ul>
     *   <li>A matched-request object with {@code matchedRequest}, {@code inputParams},
     *       {@code matchedExtension}, and {@code title}</li>
     *   <li>An empty object {@code {}} when no request in the context matches the query</li>
     * </ul>
     * <p>Both are valid production outcomes. The assertion accepts either.</p>
     *
     * @param node      the parsed generation response
     * @param testLabel short description for failure messages
     */
    public static void assertAskASystemShape(JsonNode node, String testLabel) {
        assertGenerationResponseIsObject(node, testLabel);
        // An empty object is valid when no context request matches the query
        if (node.isEmpty()) {
            LOGGER.debug("{}: Ask A System returned empty object — no matching request in context", testLabel);
            return;
        }
        boolean hasRequest = node.has("matchedRequest")
                || node.has("requestName")
                || node.has("request")
                || node.has("inputParams")
                || node.has("variables");
        assertTrue(hasRequest,
                testLabel + ": Ask A System response must contain 'matchedRequest', 'requestName',"
                        + " 'request', 'inputParams', or 'variables'");
    }

    /**
     * Asserts that a System Trigger generation response has the expected structure.
     *
     * <p>The System Trigger prompt produces one of three outcomes:</p>
     * <ul>
     *   <li>Time-based: {@code time}, {@code timeBasedRepetition}, {@code months},
     *       {@code days}, and {@code title}</li>
     *   <li>System event-based: {@code matchedRequest}, {@code inputParams},
     *       {@code matchedExtension}, and {@code title}</li>
     *   <li>An empty object {@code {}} when no request in the context matches the query
     *       and the query is not a time/schedule trigger</li>
     * </ul>
     * <p>All three are valid production outcomes. The assertion accepts any of them.</p>
     *
     * @param node      the parsed generation response
     * @param testLabel short description for failure messages
     */
    public static void assertSystemTriggerShape(JsonNode node, String testLabel) {
        assertGenerationResponseIsObject(node, testLabel);
        // An empty object is valid when no context request matches and no schedule is specified
        if (node.isEmpty()) {
            LOGGER.debug("{}: System Trigger returned empty object — no matching request or schedule", testLabel);
            return;
        }
        boolean hasKey = node.has("time")
                || node.has("timeBasedRepetition")
                || node.has("matchedRequest")
                || node.has("requestName")
                || node.has("trigger")
                || node.has("triggerType")
                || node.has("title")
                || node.has("variables");
        assertTrue(hasKey,
                testLabel + ": System Trigger response must have at least one expected top-level key");
    }

    // -----------------------------------------------------------------------
    // Person Makes A Request assertions
    // -----------------------------------------------------------------------

    /**
     * Asserts that a Person Makes A Request generation response has the required
     * top-level shape: a {@code variables} array and a {@code title} field.
     *
     * @param node      the parsed generation response
     * @param testLabel short description for failure messages
     */
    public static void assertPersonMakesRequestShape(JsonNode node, String testLabel) {
        assertRequiredKeys(node, testLabel, "variables", "title");
        assertVariablesArray(node, testLabel);
    }

    // -----------------------------------------------------------------------
    // Logging helper
    // -----------------------------------------------------------------------

    /**
     * Logs a labelled JSON node at DEBUG level — useful for diagnosing test failures
     * without flooding INFO logs during normal CI runs.
     *
     * @param label a short description (e.g. "Phase 1 response")
     * @param node  the node to log
     */
    public static void logResponse(String label, JsonNode node) {
        LOGGER.debug("{}: {}", label, node != null ? node.toPrettyString() : "<null>");
    }

    /**
     * Asserts that a JSON array field on a node is non-empty.
     *
     * @param node      the parent node
     * @param fieldName the array field name
     * @param testLabel short description for failure messages
     */
    public static void assertNonEmptyArray(JsonNode node, String fieldName, String testLabel) {
        assertTrue(node.has(fieldName),
                testLabel + ": missing field '" + fieldName + "'");
        JsonNode arr = node.get(fieldName);
        assertTrue(arr.isArray(),
                testLabel + ": '" + fieldName + "' must be a JSON array");
        assertFalse(arr.isEmpty(),
                testLabel + ": '" + fieldName + "' array must not be empty");
    }

    /**
     * Asserts that a specific field within a JSON node is a non-blank string.
     *
     * @param node      the parent node
     * @param fieldName the field name to check
     * @param testLabel short description for failure messages
     */
    public static void assertNonBlankField(JsonNode node, String fieldName, String testLabel) {
        assertTrue(node.has(fieldName),
                testLabel + ": missing field '" + fieldName + "'");
        assertFalse(node.get(fieldName).asText().isBlank(),
                testLabel + ": '" + fieldName + "' must not be blank");
    }
}
