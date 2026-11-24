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

package app.krista.extensions.ai.studio_ai.step_title;

import app.krista.extensions.ai.studio_ai.dto.ConversationDefinition;
import app.krista.extensions.ai.studio_ai.dto.ConversationStep;
import app.krista.extensions.ai.studio_ai.utils.PathAnalyzer;
import app.krista.extensions.ai.studio_ai.utils.PathNarrativeBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Utility class to extract path/sidebar data with nested step information.
 * Recursively analyzes paths and generates user-friendly summaries.
 */
public class PathDataExtractor {

    private static final Logger LOGGER = LoggerFactory.getLogger(PathDataExtractor.class);

    /**
     * Extracts path contexts from the conversation step.
     *
     * @param conversationStep       The conversation step
     * @param conversationDefinition The conversation definition
     * @param pathFilter             Optional path filter (null for all paths)
     * @param options                Options map containing extension/invoker mappings
     * @return List of PathContext objects
     */
    public static List<StepDescriptionContext.PathContext> extractPathContexts(
            ConversationStep conversationStep,
            ConversationDefinition conversationDefinition,
            String pathFilter,
            Map<String, Object> options) {

        List<StepDescriptionContext.PathContext> pathContexts = new ArrayList<>();

        LOGGER.debug("Extracting path contexts. PathFilter: {}, Has options: {}",
                pathFilter, options != null);

        PathAnalyzer analyzer = new PathAnalyzer(conversationStep, conversationDefinition);
        if (!analyzer.hasBranching()) {
            LOGGER.debug("No branching found in step");
            return pathContexts;
        }

        List<PathAnalyzer.PathInfo> paths = analyzer.analyzePaths();
        LOGGER.debug("Found {} paths before filtering", paths.size());

        // Filter paths if pathFilter is provided
        if (pathFilter != null && !pathFilter.isEmpty()) {
            paths = paths.stream()
                    .filter(p -> p.getPathName().equals(pathFilter))
                    .collect(java.util.stream.Collectors.toList());
            LOGGER.debug("After filtering by '{}': {} paths", pathFilter, paths.size());
        }

        // Build path contexts
        for (PathAnalyzer.PathInfo pathInfo : paths) {
            String pathName = pathInfo.getPathName();
            String summary = buildPathSummary(pathInfo, options);
            LOGGER.debug("Path '{}' summary: {}", pathName, summary);
            pathContexts.add(new StepDescriptionContext.PathContext(pathName, summary));
        }

        return pathContexts;
    }

    /**
     * Extracts sidebar (subroutine) contexts from the conversation step.
     *
     * @param conversationStep       The conversation step
     * @param conversationDefinition The conversation definition
     * @param sidebarFilter          Optional sidebar filter (null for all sidebars)
     * @param options                Options map containing extension/invoker mappings
     * @return List of PathContext objects for sidebars
     */
    public static List<StepDescriptionContext.PathContext> extractSidebarContexts(
            ConversationStep conversationStep,
            ConversationDefinition conversationDefinition,
            String sidebarFilter,
            Map<String, Object> options) {

        List<StepDescriptionContext.PathContext> sidebarContexts = new ArrayList<>();

        LOGGER.debug("Extracting sidebar contexts. SidebarFilter: {}, Has options: {}",
                sidebarFilter, options != null);

        PathAnalyzer analyzer = new PathAnalyzer(conversationStep, conversationDefinition);
        if (!analyzer.hasSidebars()) {
            LOGGER.debug("No sidebars found in step");
            return sidebarContexts;
        }

        List<PathAnalyzer.PathInfo> sidebars = analyzer.analyzeSidebars();
        LOGGER.debug("Found {} sidebars before filtering", sidebars.size());

        // Filter sidebars if sidebarFilter is provided
        if (sidebarFilter != null && !sidebarFilter.isEmpty()) {
            sidebars = sidebars.stream()
                    .filter(s -> s.getPathName().equals(sidebarFilter))
                    .collect(java.util.stream.Collectors.toList());
            LOGGER.debug("After filtering by '{}': {} sidebars", sidebarFilter, sidebars.size());
        }

        // Build sidebar contexts
        for (PathAnalyzer.PathInfo sidebarInfo : sidebars) {
            String sidebarName = sidebarInfo.getPathName();
            String summary = buildPathSummary(sidebarInfo, options);
            LOGGER.debug("Sidebar '{}' summary: {}", sidebarName, summary);
            sidebarContexts.add(new StepDescriptionContext.PathContext(sidebarName, summary));
        }

        return sidebarContexts;
    }

    /**
     * Builds a user-friendly summary for a single path.
     *
     * @param pathInfo The path information
     * @param options  Options map containing extension/invoker mappings
     * @return User-friendly summary string
     */
    private static String buildPathSummary(PathAnalyzer.PathInfo pathInfo, Map<String, Object> options) {
        LOGGER.debug("Building path summary for path: {}", pathInfo.getPathName());

        // Use PathNarrativeBuilder to generate narrative
        String narrative = PathNarrativeBuilder.buildNarrative(
                Collections.singletonList(pathInfo), "", options);

        if (narrative != null && !narrative.isEmpty()) {
            LOGGER.debug("Generated narrative: {}", narrative);
            return narrative;
        }

        // Fallback: build summary from step titles
        LOGGER.debug("Using fallback: building summary from step titles");
        StringBuilder summary = new StringBuilder();
        List<PathAnalyzer.StepInfo> steps = pathInfo.getSteps();

        for (int i = 0; i < steps.size(); i++) {
            PathAnalyzer.StepInfo stepInfo = steps.get(i);
            String title = stepInfo.getTitle();

            if (title != null && !title.isEmpty()) {
                summary.append(title);
                if (i < steps.size() - 1) {
                    summary.append(", then ");
                }
            }
        }

        String result = summary.length() > 0 ? summary.toString() : "No actions";
        LOGGER.debug("Fallback summary: {}", result);
        return result;
    }

    /**
     * Extracts a single path summary (for pathFilter scenarios).
     *
     * @param conversationStep       The conversation step
     * @param conversationDefinition The conversation definition
     * @param pathFilter             The path name to extract
     * @param options                Options map containing extension/invoker mappings
     * @return Path summary string, or empty if not found
     */
    public static String extractSinglePathSummary(
            ConversationStep conversationStep,
            ConversationDefinition conversationDefinition,
            String pathFilter,
            Map<String, Object> options) {

        LOGGER.debug("Extracting single path summary for pathFilter: {}", pathFilter);

        if (pathFilter == null || pathFilter.isEmpty()) {
            LOGGER.debug("PathFilter is null or empty, returning empty string");
            return "";
        }

        List<StepDescriptionContext.PathContext> pathContexts =
                extractPathContexts(conversationStep, conversationDefinition, pathFilter, options);

        if (pathContexts.isEmpty()) {
            LOGGER.warn("No path contexts found for pathFilter: {}", pathFilter);
            return "";
        }

        String summary = pathContexts.get(0).getSummary();
        LOGGER.debug("Single path summary: {}", summary);
        return summary;
    }

    /**
     * Extracts a single sidebar summary (for sidebar filter scenarios).
     *
     * @param conversationStep       The conversation step
     * @param conversationDefinition The conversation definition
     * @param sidebarFilter          The sidebar name to extract
     * @param options                Options map containing extension/invoker mappings
     * @return Sidebar summary string, or empty if not found
     */
    public static String extractSingleSidebarSummary(
            ConversationStep conversationStep,
            ConversationDefinition conversationDefinition,
            String sidebarFilter,
            Map<String, Object> options) {

        LOGGER.debug("Extracting single sidebar summary for sidebarFilter: {}", sidebarFilter);

        if (sidebarFilter == null || sidebarFilter.isEmpty()) {
            LOGGER.debug("SidebarFilter is null or empty, returning empty string");
            return "";
        }

        List<StepDescriptionContext.PathContext> sidebarContexts =
                extractSidebarContexts(conversationStep, conversationDefinition, sidebarFilter, options);

        if (sidebarContexts.isEmpty()) {
            LOGGER.warn("No sidebar contexts found for sidebarFilter: {}", sidebarFilter);
            return "";
        }

        String summary = sidebarContexts.get(0).getSummary();
        LOGGER.debug("Single sidebar summary: {}", summary);
        return summary;
    }
}

