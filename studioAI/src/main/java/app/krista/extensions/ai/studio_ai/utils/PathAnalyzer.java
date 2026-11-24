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

import app.krista.extensions.ai.studio_ai.dto.ConversationDefinition;
import app.krista.extensions.ai.studio_ai.dto.ConversationStep;
import app.krista.extensions.ai.studio_ai.dto.KristaConversationStep;
import app.krista.extensions.ai.studio_ai.dto.KristaId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

/**
 * Utility class for analyzing conversation step paths and branching structures.
 * Handles recursive analysis of nested paths (loops within decisions, decisions within loops, etc.).
 */
public class PathAnalyzer {

    private static final Logger LOGGER = LoggerFactory.getLogger(PathAnalyzer.class);
    private static final int MAX_RECURSION_DEPTH = 20;

    private final ConversationStep currentStep;
    private final ConversationDefinition conversationDef;

    /**
     * Represents information about a single path/branch in the conversation.
     */
    public static class PathInfo {
        private final String pathName;
        private final String startStepId;
        private final List<StepInfo> steps;

        public PathInfo(String pathName, String startStepId, List<StepInfo> steps) {
            this.pathName = pathName;
            this.startStepId = startStepId;
            this.steps = steps;
        }

        public String getPathName() {
            return pathName;
        }

        public String getStartStepId() {
            return startStepId;
        }

        public List<StepInfo> getSteps() {
            return steps;
        }
    }

    /**
     * Represents information about a single step within a path.
     */
    public static class StepInfo {
        private final String stepId;
        private final String title;
        private final String typeId;
        private final boolean hasNestedBranching;
        private final List<PathInfo> nestedPaths;
        private final String message;
        private final List<String> formFieldLabels;
        private final List<String> variables; // Variables being displayed (for Inform A Person)
        private final Map<String, Object> attributes;

        public StepInfo(String stepId, String title, String typeId, boolean hasNestedBranching,
                        List<PathInfo> nestedPaths, String message, List<String> formFieldLabels,
                        List<String> variables, Map<String, Object> attributes) {
            this.stepId = stepId;
            this.title = title;
            this.typeId = typeId;
            this.hasNestedBranching = hasNestedBranching;
            this.nestedPaths = nestedPaths;
            this.message = message;
            this.formFieldLabels = formFieldLabels != null ? formFieldLabels : new ArrayList<>();
            this.variables = variables != null ? variables : new ArrayList<>();
            this.attributes = attributes != null ? attributes : new HashMap<>();
        }

        public String getStepId() {
            return stepId;
        }

        public String getTitle() {
            return title;
        }

        public String getTypeId() {
            return typeId;
        }

        public boolean hasNestedBranching() {
            return hasNestedBranching;
        }

        public List<PathInfo> getNestedPaths() {
            return nestedPaths;
        }

        public String getMessage() {
            return message;
        }

        public List<String> getFormFieldLabels() {
            return formFieldLabels;
        }

        public List<String> getVariables() {
            return variables;
        }

        public Map<String, Object> getAttributes() {
            return attributes;
        }
    }

    public PathAnalyzer(ConversationStep currentStep, ConversationDefinition conversationDef) {
        this.currentStep = currentStep;
        this.conversationDef = conversationDef;
    }

    /**
     * Checks if the current step has any branching (paths or tasks).
     * @return true if the step has branching groups, false otherwise
     */
    @SuppressWarnings("unchecked")
    public boolean hasBranching() {
        Map<String, Object> branchingGroups = currentStep.getBranchingGroups();
        if (branchingGroups == null || branchingGroups.isEmpty()) {
            return false;
        }

        // Check for paths (Make a Decision)
        if (branchingGroups.containsKey("paths") && branchingGroups.get("paths") instanceof Map) {
            Map<?, ?> paths = (Map<?, ?>) branchingGroups.get("paths");
            return !paths.isEmpty();
        }

        // Check for tasks (Loop)
        if (branchingGroups.containsKey("tasks") && branchingGroups.get("tasks") instanceof Map) {
            Map<?, ?> tasks = (Map<?, ?>) branchingGroups.get("tasks");
            return !tasks.isEmpty();
        }

        return false;
    }

    /**
     * Checks if the current step has any sidebars (subroutines).
     * @return true if the step has subroutines in branching groups, false otherwise
     */
    @SuppressWarnings("unchecked")
    public boolean hasSidebars() {
        Map<String, Object> branchingGroups = currentStep.getBranchingGroups();
        if (branchingGroups == null || branchingGroups.isEmpty()) {
            return false;
        }

        if (branchingGroups.containsKey("subroutines") && branchingGroups.get("subroutines") instanceof Map) {
            Map<?, ?> subroutines = (Map<?, ?>) branchingGroups.get("subroutines");
            return !subroutines.isEmpty();
        }

        return false;
    }

    /**
     * Analyzes all paths/tasks in the current step and returns detailed information.
     * @return list of PathInfo objects containing all path details
     */
    @SuppressWarnings("unchecked")
    public List<PathInfo> analyzePaths() {
        List<PathInfo> pathInfoList = new ArrayList<>();
        Map<String, Object> branchingGroups = currentStep.getBranchingGroups();

        if (branchingGroups == null) {
            return pathInfoList;
        }

        // Analyze paths (Make a Decision)
        if (branchingGroups.containsKey("paths") && branchingGroups.get("paths") instanceof Map) {
            Map<String, Object> paths = (Map<String, Object>) branchingGroups.get("paths");
            pathInfoList.addAll(analyzePathsOrTasks(paths, "path"));
        }

        // Analyze tasks (Loop)
        if (branchingGroups.containsKey("tasks") && branchingGroups.get("tasks") instanceof Map) {
            Map<String, Object> tasks = (Map<String, Object>) branchingGroups.get("tasks");
            pathInfoList.addAll(analyzePathsOrTasks(tasks, "task"));
        }

        return pathInfoList;
    }

    /**
     * Analyzes all sidebars (subroutines) in the current step and returns detailed information.
     * @return list of PathInfo objects containing all sidebar details
     */
    @SuppressWarnings("unchecked")
    public List<PathInfo> analyzeSidebars() {
        List<PathInfo> sidebarInfoList = new ArrayList<>();
        Map<String, Object> branchingGroups = currentStep.getBranchingGroups();

        if (branchingGroups == null) {
            return sidebarInfoList;
        }

        if (branchingGroups.containsKey("subroutines") && branchingGroups.get("subroutines") instanceof Map) {
            Map<String, Object> subroutines = (Map<String, Object>) branchingGroups.get("subroutines");
            sidebarInfoList.addAll(analyzePathsOrTasks(subroutines, "sidebar"));
        }

        return sidebarInfoList;
    }

    /**
     * Analyzes a map of paths or tasks and extracts detailed information.
     * @param pathsOrTasks map of path/task names to step IDs
     * @param type         "path" or "task" for logging purposes
     * @return list of PathInfo objects
     */
    @SuppressWarnings("unchecked")
    private List<PathInfo> analyzePathsOrTasks(Map<String, Object> pathsOrTasks, String type) {
        List<PathInfo> pathInfoList = new ArrayList<>();

        for (Map.Entry<String, Object> entry : pathsOrTasks.entrySet()) {
            String pathName = entry.getKey();
            String startStepId = extractStepId(entry.getValue());

            if (startStepId == null) {
                LOGGER.warn("Could not extract step ID for {} '{}'", type, pathName);
                continue;
            }

            LOGGER.debug("Analyzing {} '{}' starting at step {}", type, pathName, startStepId);

            // Get all steps in this path
            List<StepInfo> stepsInPath = getStepsInBranch(pathName, startStepId, 0);

            pathInfoList.add(new PathInfo(pathName, startStepId, stepsInPath));
        }

        return pathInfoList;
    }

    /**
     * Extracts step ID from various object types (KristaId, Map, String).
     * @param value the value containing step ID
     * @return extracted step ID or null
     */
    @SuppressWarnings("unchecked")
    private String extractStepId(Object value) {
        if (value instanceof KristaId kristaId) {
            return kristaId.id();
        } else if (value instanceof Map) {
            Map<String, Object> map = (Map<String, Object>) value;
            if (map.containsKey("id")) {
                Object idValue = map.get("id");
                if (idValue instanceof String) {
                    return (String) idValue;
                } else if (idValue instanceof KristaId kristaId) {
                    return kristaId.id();
                }
            }
        } else if (value instanceof String) {
            return (String) value;
        }
        return null;
    }

    /**
     * Recursively finds all steps belonging to a specific branch.
     * @param branchName   the name of the branch to search for
     * @param startStepId  the starting step ID
     * @param depth        current recursion depth
     * @return list of StepInfo objects for all steps in the branch
     */
    private List<StepInfo> getStepsInBranch(String branchName, String startStepId, int depth) {
        List<StepInfo> steps = new ArrayList<>();

        if (depth > MAX_RECURSION_DEPTH) {
            LOGGER.error("Max recursion depth {} reached while analyzing branch '{}'", MAX_RECURSION_DEPTH, branchName);
            return steps;
        }

        if (conversationDef == null || conversationDef.getSteps() == null) {
            return steps;
        }

        // Find the starting step
        KristaConversationStep currentStep = findStepById(startStepId);
        if (currentStep == null) {
            LOGGER.warn("Could not find step with ID: {}", startStepId);
            return steps;
        }

        // Traverse steps in this branch
        Set<String> visitedSteps = new HashSet<>();
        traverseBranch(currentStep, branchName, steps, visitedSteps, depth);

        return steps;
    }

    /**
     * Traverses a branch and collects all steps.
     * @param step         current step
     * @param branchName   branch name to match
     * @param steps        list to collect steps
     * @param visitedSteps set to track visited steps (prevent infinite loops)
     * @param depth        current recursion depth
     */
    @SuppressWarnings("unchecked")
    private void traverseBranch(KristaConversationStep step, String branchName, List<StepInfo> steps,
                                Set<String> visitedSteps, int depth) {
        if (step == null || visitedSteps.contains(step.getId().id())) {
            return;
        }
        visitedSteps.add(step.getId().id());
        String message = extractMessage(step);
        List<String> formFieldLabels = extractFormFieldLabels(step);
        List<String> variables = extractVariables(step);
        boolean hasNested = hasNestedBranching(step);
        List<PathInfo> nestedPaths = new ArrayList<>();

        if (hasNested) {
            nestedPaths = analyzeNestedPaths(step, depth + 1);
        }
        StepInfo stepInfo = new StepInfo(step.getId().id(), step.getTitle(), step.getType().id(), hasNested, nestedPaths,
                message, formFieldLabels, variables, step.getAttributes());
        steps.add(stepInfo);
        // Find next step
        if (step.getNextStepId() != null) {
            KristaConversationStep nextStep = findStepById(step.getNextStepId().id());
            if (nextStep != null) {
                traverseBranch(nextStep, branchName, steps, visitedSteps, depth);
            }
        }
    }

    /**
     * Finds a step by its ID in the conversation definition.
     * @param stepId the step ID to find
     * @return the KristaConversationStep or null if not found
     */
    private KristaConversationStep findStepById(String stepId) {
        if (stepId == null || conversationDef == null || conversationDef.getSteps() == null) {
            return null;
        }
        for (KristaConversationStep step : conversationDef.getSteps()) {
            if (step.getId() != null && stepId.equals(step.getId().id())) {
                return step;
            }
        }
        return null;
    }

    /**
     * Checks if a step has nested branching (paths or tasks).
     * @param step the step to check
     * @return true if step has branching groups
     */
    @SuppressWarnings("unchecked")
    private boolean hasNestedBranching(KristaConversationStep step) {
        if (step.getBranchingGroups() == null || step.getBranchingGroups().isEmpty()) {
            return false;
        }

        Map<String, Object> branchingGroups = step.getBranchingGroups();

        // Check for paths
        if (branchingGroups.containsKey("paths") && branchingGroups.get("paths") instanceof Map) {
            Map<?, ?> paths = (Map<?, ?>) branchingGroups.get("paths");
            if (!paths.isEmpty()) {
                return true;
            }
        }

        // Check for tasks
        if (branchingGroups.containsKey("tasks") && branchingGroups.get("tasks") instanceof Map) {
            Map<?, ?> tasks = (Map<?, ?>) branchingGroups.get("tasks");
            if (!tasks.isEmpty()) {
                return true;
            }
        }

        // Check for subroutines (sidebars)
        if (branchingGroups.containsKey("subroutines") && branchingGroups.get("subroutines") instanceof Map) {
            Map<?, ?> subroutines = (Map<?, ?>) branchingGroups.get("subroutines");
            if (!subroutines.isEmpty()) {
                return true;
            }
        }

        return false;
    }

    /**
     * Analyzes nested paths within a step.
     * @param step  the step containing nested paths
     * @param depth current recursion depth
     * @return list of nested PathInfo objects
     */
    @SuppressWarnings("unchecked")
    private List<PathInfo> analyzeNestedPaths(KristaConversationStep step, int depth) {
        List<PathInfo> nestedPaths = new ArrayList<>();

        if (depth > MAX_RECURSION_DEPTH) {
            LOGGER.error("Max recursion depth {} reached while analyzing nested paths", MAX_RECURSION_DEPTH);
            return nestedPaths;
        }

        Map<String, Object> branchingGroups = step.getBranchingGroups();
        if (branchingGroups == null) {
            return nestedPaths;
        }

        // Analyze nested paths
        if (branchingGroups.containsKey("paths") && branchingGroups.get("paths") instanceof Map) {
            Map<String, Object> paths = (Map<String, Object>) branchingGroups.get("paths");
            for (Map.Entry<String, Object> entry : paths.entrySet()) {
                String pathName = entry.getKey();
                String startStepId = extractStepId(entry.getValue());
                if (startStepId != null) {
                    List<StepInfo> stepsInPath = getStepsInBranch(pathName, startStepId, depth);
                    nestedPaths.add(new PathInfo(pathName, startStepId, stepsInPath));
                }
            }
        }

        // Analyze nested tasks
        if (branchingGroups.containsKey("tasks") && branchingGroups.get("tasks") instanceof Map) {
            Map<String, Object> tasks = (Map<String, Object>) branchingGroups.get("tasks");
            for (Map.Entry<String, Object> entry : tasks.entrySet()) {
                String taskName = entry.getKey();
                String startStepId = extractStepId(entry.getValue());
                if (startStepId != null) {
                    List<StepInfo> stepsInTask = getStepsInBranch(taskName, startStepId, depth);
                    nestedPaths.add(new PathInfo(taskName, startStepId, stepsInTask));
                }
            }
        }

        // Analyze nested subroutines (sidebars)
        if (branchingGroups.containsKey("subroutines") && branchingGroups.get("subroutines") instanceof Map) {
            Map<String, Object> subroutines = (Map<String, Object>) branchingGroups.get("subroutines");
            for (Map.Entry<String, Object> entry : subroutines.entrySet()) {
                String sidebarName = entry.getKey();
                String startStepId = extractStepId(entry.getValue());
                if (startStepId != null) {
                    List<StepInfo> stepsInSidebar = getStepsInBranch(sidebarName, startStepId, depth);
                    nestedPaths.add(new PathInfo(sidebarName, startStepId, stepsInSidebar));
                }
            }
        }

        return nestedPaths;
    }

    /**
     * Extracts message from step attributes (for Inform/Ask steps).
     * @param step the step
     * @return extracted message or empty string
     */
    @SuppressWarnings("unchecked")
    private String extractMessage(KristaConversationStep step) {
        if (step.getAttributes() == null) {
            return "";
        }
        Map<String, Object> attributes = step.getAttributes();
        if (attributes.containsKey("messageTemplate") && attributes.get("messageTemplate") instanceof Map) {
            Map<String, Object> messageTemplate = (Map<String, Object>) attributes.get("messageTemplate");
            if (messageTemplate.containsKey("message")) {
                String message = (String) messageTemplate.get("message");
                if (message != null) {
                    // Remove HTML tags
                    return message.replaceAll("<[^>]+>", "").trim();
                }
            }
        }

        return "";
    }

    /**
     * Extracts form field labels from step attributes.
     * @param step the step
     * @return list of field labels
     */
    @SuppressWarnings("unchecked")
    private List<String> extractFormFieldLabels(KristaConversationStep step) {
        List<String> labels = new ArrayList<>();

        if (step.getAttributes() == null) {
            return labels;
        }

        Map<String, Object> attributes = step.getAttributes();
        if (!attributes.containsKey("form") || !(attributes.get("form") instanceof Map)) {
            return labels;
        }

        Map<String, Object> form = (Map<String, Object>) attributes.get("form");
        if (!form.containsKey("pages") || !(form.get("pages") instanceof List)) {
            return labels;
        }

        List<Map<String, Object>> pages = (List<Map<String, Object>>) form.get("pages");
        for (Map<String, Object> page : pages) {
            if (page.containsKey("pageFields") && page.get("pageFields") instanceof List) {
                List<Map<String, Object>> pageFields = (List<Map<String, Object>>) page.get("pageFields");
                for (Map<String, Object> pageField : pageFields) {
                    if (pageField.containsKey("label")) {
                        String label = (String) pageField.get("label");
                        if (label != null && !label.trim().isEmpty()) {
                            labels.add(label);
                        }
                    }
                }
            }
        }

        return labels;
    }

    /**
     * Extracts variable names from step attributes (for Inform A Person steps).
     * Inform steps display existing context variables to the user.
     * @param step the step
     * @return list of variable names being displayed
     */
    @SuppressWarnings("unchecked")
    private List<String> extractVariables(KristaConversationStep step) {
        List<String> variables = new ArrayList<>();

        LOGGER.debug("=== EXTRACTING VARIABLES ===");
        LOGGER.debug("Step ID: {}", step.getId() != null ? step.getId().id() : "null");
        LOGGER.debug("Step Type: {}", step.getType() != null ? step.getType().id() : "null");
        LOGGER.debug("Step Title: {}", step.getTitle());

        if (step.getAttributes() == null) {
            LOGGER.debug("Attributes is NULL");
            return variables;
        }

        Map<String, Object> attributes = step.getAttributes();
        LOGGER.debug("Attributes keys: {}", attributes.keySet());

        // Check if variables exist in attributes
        if (attributes.containsKey("variables")) {
            Object variablesObj = attributes.get("variables");
            LOGGER.debug("Found 'variables' in attributes. Type: {}", variablesObj != null ? variablesObj.getClass().getName() : "null");
            LOGGER.debug("Variables value: {}", variablesObj);

            if (variablesObj instanceof List) {
                List<Object> variablesList = (List<Object>) variablesObj;
                LOGGER.debug("Variables list size: {}", variablesList.size());

                for (int i = 0; i < variablesList.size(); i++) {
                    Object varObj = variablesList.get(i);
                    LOGGER.debug("Variable[{}] type: {}, value: {}", i, varObj != null ? varObj.getClass().getName() : "null", varObj);

                    if (varObj instanceof Map) {
                        Map<String, Object> varMap = (Map<String, Object>) varObj;
                        LOGGER.debug("Variable[{}] is Map with keys: {}", i, varMap.keySet());

                        // Variable structure has "name" field
                        if (varMap.containsKey("name")) {
                            String varName = (String) varMap.get("name");
                            if (varName != null && !varName.trim().isEmpty()) {
                                variables.add(varName);
                                LOGGER.debug("Added variable from Map: {}", varName);
                            }
                        }
                    } else if (varObj instanceof String) {
                        // Sometimes variables are just strings
                        String varName = (String) varObj;
                        if (!varName.trim().isEmpty()) {
                            variables.add(varName);
                            LOGGER.debug("Added variable from String: {}", varName);
                        }
                    }
                }
            }
        } else {
            LOGGER.debug("'variables' key NOT found in attributes");
        }

        // Also check form.pages[0].pageFields for variable labels (alternative location)
        if (attributes.containsKey("form") && attributes.get("form") instanceof Map) {
            Map<String, Object> form = (Map<String, Object>) attributes.get("form");
            LOGGER.debug("Found 'form' in attributes");

            if (form.containsKey("pages") && form.get("pages") instanceof List) {
                List<Map<String, Object>> pages = (List<Map<String, Object>>) form.get("pages");
                LOGGER.debug("Form has {} pages", pages.size());

                if (!pages.isEmpty() && pages.get(0).containsKey("pageFields")) {
                    List<Map<String, Object>> pageFields = (List<Map<String, Object>>) pages.get(0).get("pageFields");
                    LOGGER.debug("First page has {} pageFields", pageFields.size());

                    for (Map<String, Object> pageField : pageFields) {
                        if (pageField.containsKey("label")) {
                            String label = (String) pageField.get("label");
                            LOGGER.debug("Found pageField with label: {}", label);
                            if (label != null && !label.trim().isEmpty() && !variables.contains(label)) {
                                variables.add(label);
                                LOGGER.debug("Added variable from pageField: {}", label);
                            }
                        }
                    }
                }
            }
        }

        LOGGER.debug("Final extracted variables: {}", variables);
        LOGGER.debug("=== END EXTRACTING VARIABLES ===");
        return variables;
    }
}
