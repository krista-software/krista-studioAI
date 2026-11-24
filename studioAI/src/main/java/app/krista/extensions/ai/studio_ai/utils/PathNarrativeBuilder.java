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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Utility class to convert PathInfo objects into natural language narratives.
 * Generates human-readable descriptions without technical IDs or jargon.
 */
public class PathNarrativeBuilder {

    private static final Logger LOGGER = LoggerFactory.getLogger(PathNarrativeBuilder.class);
    // Removed MAX_STEPS_BEFORE_SUMMARY limit - we want detailed descriptions for ALL steps, no matter how many

    /**
     * Builds a natural language narrative from a list of paths.
     *
     * @param paths list of PathInfo objects
     * @param contextDescription description of the context (e.g., "in the loop", "for this decision")
     * @param options Options map containing extension/invoker mappings
     * @return natural language narrative
     */
    public static String buildNarrative(List<PathAnalyzer.PathInfo> paths, String contextDescription, Map<String, Object> options) {
        if (paths == null || paths.isEmpty()) {
            LOGGER.debug("No paths to build narrative for");
            return "";
        }

        LOGGER.debug("Building narrative for {} path(s)", paths.size());
        StringBuilder narrative = new StringBuilder();

        if (paths.size() == 1) {
            // Single path - describe steps directly
            PathAnalyzer.PathInfo path = paths.get(0);
            narrative.append(buildStepsNarrative(path.getSteps(), options));
        } else {
            // Multiple paths - describe each path
            narrative.append(buildMultiplePathsNarrative(paths, contextDescription, options));
        }

        LOGGER.debug("Generated narrative: {}", narrative.toString());
        return narrative.toString();
    }

    /**
     * Builds narrative for multiple paths (e.g., decision branches).
     *
     * @param paths list of paths
     * @param contextDescription context description
     * @param options Options map containing extension/invoker mappings
     * @return narrative string
     */
    private static String buildMultiplePathsNarrative(List<PathAnalyzer.PathInfo> paths, String contextDescription, Map<String, Object> options) {
        StringBuilder narrative = new StringBuilder();

        for (int i = 0; i < paths.size(); i++) {
            PathAnalyzer.PathInfo path = paths.get(i);
            String pathName = path.getPathName();

            if (i == 0) {
                narrative.append("if ").append(pathName).append(", ");
            } else if (i == paths.size() - 1) {
                narrative.append("; otherwise, ");
            } else {
                narrative.append("; if ").append(pathName).append(", ");
            }

            narrative.append(buildStepsNarrative(path.getSteps(), options));
        }

        return narrative.toString();
    }

    /**
     * Builds narrative for a list of steps.
     * Always describes ALL steps in detail, regardless of count.
     *
     * @param steps list of StepInfo objects
     * @param options Options map containing extension/invoker mappings
     * @return narrative string
     */
    private static String buildStepsNarrative(List<PathAnalyzer.StepInfo> steps, Map<String, Object> options) {
        if (steps == null || steps.isEmpty()) {
            return "no actions";
        }

        // Always describe all steps in detail - no summarization
        return describeStepsInDetail(steps, options);
    }

    /**
     * Describes ALL steps in complete detail, regardless of count.
     * Provides thorough descriptions of every action, including nested paths, loops, and sidebars.
     *
     * @param steps list of steps
     * @param options Options map containing extension/invoker mappings
     * @return comprehensive detailed narrative
     */
    private static String describeStepsInDetail(List<PathAnalyzer.StepInfo> steps, Map<String, Object> options) {
        StringBuilder narrative = new StringBuilder();

        for (int i = 0; i < steps.size(); i++) {
            PathAnalyzer.StepInfo step = steps.get(i);

            if (i > 0) {
                narrative.append(", then ");
            }

            String stepDesc = describeStep(step, options);
            LOGGER.debug("Step {}: {} -> {}", i, step.getTypeId(), stepDesc);
            narrative.append(stepDesc);

            // Add nested paths/branches if present (for decisions, loops, sidebars)
            // This ensures we describe EVERY route and EVERY step inside each route
            if (step.hasNestedBranching() && step.getNestedPaths() != null && !step.getNestedPaths().isEmpty()) {
                narrative.append(" (");
                String nestedNarrative = buildNarrative(step.getNestedPaths(), "", options);
                narrative.append(nestedNarrative);
                narrative.append(")");
                LOGGER.debug("Added nested paths for step {}: {}", i, nestedNarrative);
            }
        }

        return narrative.toString();
    }

    // Removed summarizeSteps method - we now always describe all steps in detail

    /**
     * Describes a single step in natural language.
     *
     * @param step the step to describe
     * @param options Options map containing extension/invoker mappings
     * @return natural language description
     */
    @SuppressWarnings("unchecked")
    private static String describeStep(PathAnalyzer.StepInfo step, Map<String, Object> options) {
        String typeId = step.getTypeId();
        String message = step.getMessage();
        List<String> formFields = step.getFormFieldLabels();
        List<String> variables = step.getVariables();
        Map<String, Object> attributes = step.getAttributes();

        switch (typeId) {
            case "CST_1030": // Inform a Person
                StringBuilder informDesc = new StringBuilder("informs the user");

                // Add variables being displayed
                if (!variables.isEmpty()) {
                    informDesc.append(" showing ").append(String.join(", ", variables));
                }

                // Add message if present
                if (message != null && !message.isEmpty()) {
                    if (!variables.isEmpty()) {
                        informDesc.append(" with message: \"").append(message).append("\"");
                    } else {
                        informDesc.append(": \"").append(message).append("\"");
                    }
                }

                return informDesc.toString();

            case "CST_1040": // Ask a Person
                if (!formFields.isEmpty()) {
                    String fields = String.join(", ", formFields);
                    if (message != null && !message.isEmpty()) {
                        return "asks the user for " + fields + " (\"" + message + "\")";
                    }
                    return "asks the user for " + fields;
                }
                if (message != null && !message.isEmpty()) {
                    return "asks the user: \"" + message + "\"";
                }
                return "asks the user for information";

            case "CST_1070": // Make a Decision
                return describeDecision(attributes);

            case "CST_1100": // Repeat Steps in Loop
                return describeLoop(attributes);

            case "CST_1010": // Person Makes a Request
                if (!formFields.isEmpty()) {
                    return "user provides " + String.join(", ", formFields);
                }
                return "user makes a request";

            case "CST_1050": // Ask a System
                return describeAskASystem(attributes, options);

            case "CST_1080": // End
                return "ends";

            default:
                return step.getTitle().toLowerCase();
        }
    }

    /**
     * Describes a decision step.
     *
     * @param attributes step attributes
     * @return description
     */
    @SuppressWarnings("unchecked")
    private static String describeDecision(Map<String, Object> attributes) {
        if (attributes.containsKey("conditionType")) {
            String conditionType = (String) attributes.get("conditionType");
            if ("switchCase".equals(conditionType) && attributes.containsKey("condition")) {
                Map<String, Object> condition = (Map<String, Object>) attributes.get("condition");
                if (condition.containsKey("expression")) {
                    String expr = (String) condition.get("expression");
                    // Try to extract field name from expression
                    String fieldName = extractFieldNameFromExpression(expr);
                    return "makes a decision based on " + fieldName;
                }
            }
        }
        return "makes a decision";
    }

    /**
     * Describes a loop step.
     *
     * @param attributes step attributes
     * @return description
     */
    @SuppressWarnings("unchecked")
    private static String describeLoop(Map<String, Object> attributes) {
        StringBuilder desc = new StringBuilder("repeats");

        if (attributes.containsKey("maxLoopCount")) {
            desc.append(" up to ").append(attributes.get("maxLoopCount")).append(" times");
        }

        if (attributes.containsKey("loopingType")) {
            String loopingType = (String) attributes.get("loopingType");
            if ("condition".equals(loopingType) && attributes.containsKey("condition")) {
                Map<String, Object> condition = (Map<String, Object>) attributes.get("condition");
                if (condition.containsKey("expression")) {
                    desc.append(" while ").append(condition.get("expression"));
                }
            } else if ("collection".equals(loopingType) && attributes.containsKey("collection")) {
                Map<String, Object> collection = (Map<String, Object>) attributes.get("collection");
                if (collection.containsKey("expression")) {
                    String expr = (String) collection.get("expression");
                    String fieldName = extractFieldNameFromExpression(expr);
                    desc.append(" for each item in ").append(fieldName);
                }
            }
        }

        return desc.toString();
    }

    /**
     * Extracts an invoker id from the {@code extensionInvoker} attribute, which may be either a
     * plain id String or an object such as {@code {"id":"INV_..."}}.
     *
     * @param raw the raw {@code extensionInvoker} attribute value
     * @return the invoker id, or {@code null} if it cannot be resolved
     */
    private static String extractInvokerId(Object raw) {

        if (raw instanceof String invokerId) {
            return invokerId;
        }
        if (raw instanceof Map<?, ?> invokerMap) {
            Object id = invokerMap.get("id");
            return id != null ? id.toString() : null;
        }
        return null;
    }

    /**
     * Describes an Ask A System step with extension and request details.
     *
     * @param attributes step attributes
     * @param options Options map containing extension/invoker mappings
     * @return description
     */
    @SuppressWarnings("unchecked")
    private static String describeAskASystem(Map<String, Object> attributes, Map<String, Object> options) {
        StringBuilder desc = new StringBuilder();

        LOGGER.debug("=== describeAskASystem called ===");
        LOGGER.debug("attributes is null: {}", attributes == null);
        if (attributes != null) {
            LOGGER.debug("attributes keys: {}", attributes.keySet());
            LOGGER.debug("attributes contains 'extensionInvoker': {}", attributes.containsKey("extensionInvoker"));
        }
        LOGGER.debug("options is null: {}", options == null);
        if (options != null) {
            LOGGER.debug("options keys: {}", options.keySet());
            LOGGER.debug("options contains 'invoker': {}", options.containsKey("invoker"));
        }

        // Try to extract extension name
        String extensionName = null;
        if (attributes != null && attributes.containsKey("extensionInvoker") && options != null && options.containsKey("invoker")) {
            String invokerId = extractInvokerId(attributes.get("extensionInvoker"));
            LOGGER.debug("Looking up extension name for invoker ID: {}", invokerId);

            Map<String, String> invoker = (Map<String, String>) options.get("invoker");
            LOGGER.debug("invoker map size: {}", invoker.size());
            for (Map.Entry<String, String> entry : invoker.entrySet()) {
                LOGGER.debug("Checking invoker entry: key='{}', value='{}'", entry.getKey(), entry.getValue());
                if (entry.getValue().equals(invokerId)) {
                    extensionName = entry.getKey();
                    LOGGER.debug("Found extension name: {}", extensionName);
                    break;
                }
            }
            if (extensionName == null) {
                LOGGER.warn("Extension name NOT found for invoker ID: {}", invokerId);
            }
        } else {
            LOGGER.warn("Skipping extension name lookup - attributes null: {}, has extensionInvoker: {}, options null: {}, has invoker: {}",
                    attributes == null,
                    attributes != null && attributes.containsKey("extensionInvoker"),
                    options == null,
                    options != null && options.containsKey("invoker"));
        }

        // Try to extract request name
        String requestName = null;
        LOGGER.debug("Checking for catalog request...");
        if (attributes != null && attributes.containsKey("request")) {
            Map<String, Object> request = (Map<String, Object>) attributes.get("request");
            LOGGER.debug("request object: {}", request);
            if (request != null && request.containsKey("name")) {
                requestName = (String) request.get("name");
                LOGGER.debug("Found request name: {}", requestName);
            } else {
                LOGGER.debug("request is null or doesn't contain 'name' key");
            }
        } else {
            LOGGER.debug("attributes is null or doesn't contain 'request' key");
        }

        // Try to extract entity request details
        String entityOperation = null;
        String entityName = null;
        LOGGER.debug("Checking for entity request...");
        if (attributes != null && attributes.containsKey("entityRequest")) {
            Map<String, Object> entityRequest = (Map<String, Object>) attributes.get("entityRequest");
            LOGGER.debug("entityRequest object: {}", entityRequest);
            if (entityRequest != null) {
                entityOperation = (String) entityRequest.get("operationType");

                Map<String, Object> field = (Map<String, Object>) entityRequest.get("field");
                if (field != null) {
                    Map<String, Object> fieldAttributes = (Map<String, Object>) field.get("attributes");
                    if (fieldAttributes != null) {
                        Map<String, Object> entityTypeDomain = (Map<String, Object>) fieldAttributes.get("entityTypeDomain");
                        if (entityTypeDomain != null) {
                            entityName = (String) entityTypeDomain.get("entityName");
                            LOGGER.debug("Found entity: {} with operation: {}", entityName, entityOperation);
                        }
                    }
                }
            }
        } else {
            LOGGER.debug("attributes is null or doesn't contain 'entityRequest' key");
        }

        // Build description
        if (requestName != null && !requestName.isEmpty()) {
            if (extensionName != null && !extensionName.isEmpty()) {
                desc.append(extensionName).append(" extension's '").append(requestName).append("' request");
            } else {
                desc.append("calls '").append(requestName).append("' request");
            }
        } else if (entityOperation != null && entityName != null) {
            String operation = entityOperation.equals("Query") ? "searches" :
                             entityOperation.equals("Add") ? "creates" :
                             entityOperation.toLowerCase() + "s";
            if (extensionName != null && !extensionName.isEmpty()) {
                desc.append(extensionName).append(" extension ").append(operation).append(" ").append(entityName).append(" entity");
            } else {
                desc.append(operation).append(" ").append(entityName).append(" entity");
            }
        } else {
            desc.append("contacts the system");
        }

        String result = desc.toString();
        LOGGER.debug("Ask A System description: {}", result);
        return result;
    }

    /**
     * Extracts field name from JavaScript expression.
     *
     * @param expression the expression
     * @return extracted field name or the expression itself
     */
    private static String extractFieldNameFromExpression(String expression) {
        if (expression == null || expression.isEmpty()) {
            return "a value";
        }

        // Try to extract from vars.inScope("current").get("FieldName")
        if (expression.contains(".get(\"")) {
            int start = expression.indexOf(".get(\"") + 6;
            int end = expression.indexOf("\"", start);
            if (end > start) {
                return expression.substring(start, end);
            }
        }

        // Try to extract from current.FieldName
        if (expression.startsWith("current.")) {
            return expression.substring(8);
        }

        return expression;
    }
}

