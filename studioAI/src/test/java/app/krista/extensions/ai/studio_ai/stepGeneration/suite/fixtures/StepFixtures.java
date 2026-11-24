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

package app.krista.extensions.ai.studio_ai.stepGeneration.suite.fixtures;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Loads the canonical blank step JSONs and the empty-conversation wrapper from test classpath
 * resources at {@code src/test/resources/fixtures/stepGeneration/}.
 *
 * <p>"Blank" means the JSON shape that the Krista UI sends to the catalog method when a step is
 * just added but the AI has not yet filled it. Each blank carries the step type, an empty form,
 * and the bookkeeping keys ({@code branchingGroups}, {@code translations}, {@code manageInfoConfig}).
 * Workspace identifiers in these files have been replaced with deterministic placeholders so the
 * suite is portable across environments.</p>
 *
 * <p>Step type → resource name:</p>
 * <ul>
 *   <li>{@code CST_1010} Person Makes a Request</li>
 *   <li>{@code CST_1020} System Trigger</li>
 *   <li>{@code CST_1030} Inform a Person</li>
 *   <li>{@code CST_1040} Ask a Person</li>
 *   <li>{@code CST_1050} Ask a System</li>
 *   <li>{@code CST_1070} Make a Decision</li>
 *   <li>{@code CST_1075} Call Another Conversation</li>
 *   <li>{@code CST_1100} Loop</li>
 *   <li>{@code CST_1130} Manage Information</li>
 * </ul>
 */
public final class StepFixtures {

    private static final Logger LOGGER = LoggerFactory.getLogger(StepFixtures.class);

    private static final String FIXTURE_ROOT = "fixtures/stepGeneration/";
    private static final String CONVERSATION_WRAPPER = FIXTURE_ROOT + "conversation_wrapper.json";

    /** All nine step types supported by the Step Generation feature. */
    public static final String[] SUPPORTED_STEP_TYPES = {
            "CST_1010", "CST_1020", "CST_1030", "CST_1040", "CST_1050",
            "CST_1070", "CST_1075", "CST_1100", "CST_1130"
    };

    private static final Map<String, String> CACHE = new HashMap<>();

    private StepFixtures() {

    }

    /**
     * Returns the blank step JSON for the supplied step type as a raw string.
     *
     * @param stepType CST_xxxx code
     * @return the blank step JSON
     * @throws IllegalArgumentException when the step type is unknown
     */
    public static String blankStepJson(String stepType) {

        String resource = FIXTURE_ROOT + "blank_" + stepType + ".json";
        return loadResource(resource, "blank step JSON for " + stepType);
    }

    /**
     * Returns the conversation-definition wrapper used when the new step is being inserted into a
     * non-empty conversation. Use {@link app.krista.extensions.ai.studio_ai.stepGeneration.suite.base.TestDataBuilder#conversation()}
     * to build a from-scratch conversation instead of editing this fixture.
     *
     * @return the conversation wrapper JSON
     */
    public static String conversationWrapper() {

        return loadResource(CONVERSATION_WRAPPER, "conversation wrapper");
    }

    private static String loadResource(String path, String description) {

        String cached = CACHE.get(path);
        if (cached != null) {
            return cached;
        }
        ClassLoader cl = Thread.currentThread().getContextClassLoader();
        try (InputStream is = cl.getResourceAsStream(path)) {
            if (is == null) {
                throw new IllegalArgumentException("Could not find " + description + " at classpath: " + path);
            }
            String content = new String(is.readAllBytes(), StandardCharsets.UTF_8);
            CACHE.put(path, content);
            return content;
        } catch (IOException e) {
            throw new RuntimeException("Failed to read " + description + " from " + path, e);
        }
    }
}
