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
import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;

import java.util.List;
import java.util.regex.Matcher;

import static app.krista.extensions.ai.studio_ai.constants.Constants.DEFAULT_ZONE;
import static app.krista.extensions.ai.studio_ai.constants.PromptConstants.CONTEXT_VARIABLES;
import static app.krista.extensions.ai.studio_ai.constants.PromptConstants.DATE;
import static app.krista.extensions.ai.studio_ai.utils.ExtensionUtils.buildDateContext;

public class TestSamplesForFieldsPrompt {

    private final String base;
    private final String examples;

    private static TestSamplesForFieldsPrompt INSTANCE;

    private TestSamplesForFieldsPrompt(String base, String examples) {
        this.base = base;
        this.examples = examples;
    }

    public static String get(List<AIContextVariable> contextVariables) {
        String dateContext = buildDateContext(DEFAULT_ZONE);
        if (INSTANCE != null) {
            return INSTANCE.base
                    .replaceAll(DATE, Matcher.quoteReplacement(dateContext))
                    .replaceAll(CONTEXT_VARIABLES, Matcher.quoteReplacement(contextVariables.toString()))
                    + INSTANCE.examples;
        }
        String base = ResourceLoader.getResourceFileAsString("prompts/test_samples_for_fields.txt");
        String examples = ResourceLoader.getResourceFileAsString("examples/test_samples_for_fields.txt");
        INSTANCE = new TestSamplesForFieldsPrompt(base, examples);
        return INSTANCE.base
                .replaceAll(DATE, Matcher.quoteReplacement(dateContext))
                .replaceAll(CONTEXT_VARIABLES, Matcher.quoteReplacement(contextVariables.toString()))
                + INSTANCE.examples;
    }

}
