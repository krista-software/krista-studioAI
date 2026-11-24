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

package app.krista.extensions.ai.studio_ai.prompts;

import app.krista.extensions.ai.studio_ai.constants.ResourceLoader;
import app.krista.extensions.ai.studio_ai.dto.ExpectedOutput;

import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;

import static app.krista.extensions.ai.studio_ai.constants.Constants.DEFAULT_ZONE;
import static app.krista.extensions.ai.studio_ai.constants.PromptConstants.*;
import static app.krista.extensions.ai.studio_ai.utils.ExtensionUtils.buildDateContext;

public class SolveAProblemPrompt {

    private static final String FORCE_SCRIPT_SYSTEM_PROMPT_PATH = "prompts/solve_a_problem_force_script_system.txt";
    private static final String TOTAL_ITEM_COUNTS_PLACEHOLDER = "<<TOTAL_ITEM_COUNTS>>";

    private final String systemPromptTemplate;
    private final String forceScriptSystemPromptTemplate;
    private final String userPromptTemplate;
    private final String examples;

    private static SolveAProblemPrompt INSTANCE;

    private SolveAProblemPrompt(String systemPromptTemplate, String forceScriptSystemPromptTemplate, String userPromptTemplate, String examples) {
        this.systemPromptTemplate = systemPromptTemplate;
        this.forceScriptSystemPromptTemplate = forceScriptSystemPromptTemplate;
        this.userPromptTemplate = userPromptTemplate;
        this.examples = examples;
    }

    public static SolveAProblemPrompt getInstance() {
        if (INSTANCE == null) {
            String system = ResourceLoader.getResourceFileAsString("prompts/solve_a_problem_system.txt");
            String forceScriptSystem = ResourceLoader.getResourceFileAsString(FORCE_SCRIPT_SYSTEM_PROMPT_PATH);
            String user = ResourceLoader.getResourceFileAsString("prompts/solve_a_problem_user.txt");
            String examples = ResourceLoader.getResourceFileAsString("examples/solve_a_problem.txt");
            INSTANCE = new SolveAProblemPrompt(system, forceScriptSystem, user, examples);
        }
        return INSTANCE;
    }

    public static String getSystemPrompt() {
        SolveAProblemPrompt instance = getInstance();
        return instance.systemPromptTemplate + "\n\n" + instance.examples;
    }

    public static String getUserPrompt(String query, String contextVariables, String ignoredFiles, List<ExpectedOutput> expectedOutputs, String dataSizeGuidance) {
        SolveAProblemPrompt instance = getInstance();
        String dateContext = buildDateContext(DEFAULT_ZONE);
        String fullContext = contextVariables + ignoredFiles;

        return instance.userPromptTemplate
                .replaceAll(DATE, Matcher.quoteReplacement(dateContext))
                .replaceAll(QUERY, Matcher.quoteReplacement(query))
                .replaceAll(CONTEXT_VARIABLES, Matcher.quoteReplacement(fullContext))
                .replaceAll(EXPECTED_OUTPUTS, Matcher.quoteReplacement(expectedOutputs.toString()))
                + dataSizeGuidance;  // Add data size guidance at the end
    }

    // Backward compatibility - for any code that doesn't pass dataSizeGuidance
    public static String getUserPrompt(String query, String contextVariables, String ignoredFiles, List<ExpectedOutput> expectedOutputs) {
        return getUserPrompt(query, contextVariables, ignoredFiles, expectedOutputs, "");
    }

    public static String getForceScriptSystemPrompt(Map<String, Integer> totalItemCounts, int sampleSize) {

        String counts = formatItemCounts(totalItemCounts, sampleSize);
        return getInstance().forceScriptSystemPromptTemplate
                .replace(TOTAL_ITEM_COUNTS_PLACEHOLDER, counts);
    }

    public static String getForceScriptUserPrompt(String query, String sampledInputVariablesJson, String ignoredFiles, List<ExpectedOutput> expectedOutputs) {

        String dataSizeGuidance = "\nINPUT DATA SIZE: SAMPLE (script required)\n";
        return getUserPrompt(query, sampledInputVariablesJson, ignoredFiles, expectedOutputs, dataSizeGuidance);
    }

    private static String formatItemCounts(Map<String, Integer> totalItemCounts, int sampleSize) {

        if (totalItemCounts == null || totalItemCounts.isEmpty()) {
            return "(unknown)";
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Integer> entry : totalItemCounts.entrySet()) {

            sb.append("- ")
              .append(entry.getKey())
              .append(": ")
              .append(String.format("%,d", entry.getValue()))
              .append(" items total (showing ")
              .append(sampleSize)
              .append(" sample items)\n");
        }
        return sb.toString().stripTrailing();
    }
}
