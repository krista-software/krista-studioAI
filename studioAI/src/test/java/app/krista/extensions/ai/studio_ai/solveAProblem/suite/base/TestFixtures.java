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

package app.krista.extensions.ai.studio_ai.solveAProblem.suite.base;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * Loads shared test fixtures from {@code src/test/resources/solve-a-problem-fixtures/}.
 * Eliminates duplicated inline JSON across tests.
 *
 * <p><b>Usage:</b></p>
 * <pre>{@code
 * List<Map<String, Object>> employees = TestFixtures.loadList("employees-salaries.json");
 * String article = TestFixtures.loadText("climate-article.txt");
 * }</pre>
 *
 * <p>If the same data is needed in 3+ tests, move it here. One-off data stays inline.</p>
 */
public final class TestFixtures {

    private static final String FIXTURES_DIR = "solve-a-problem-fixtures/";
    private static final Gson GSON = new Gson();

    private TestFixtures() {
    }

    /**
     * Loads a JSON array fixture as a list of maps.
     *
     * @param fileName filename inside solve-a-problem-fixtures/
     * @return parsed list
     */
    public static List<Map<String, Object>> loadList(String fileName) {

        String json = loadText(fileName);
        return GSON.fromJson(json, new TypeToken<List<Map<String, Object>>>() {}.getType());
    }

    /**
     * Loads a plain text file as a string.
     *
     * @param fileName filename inside solve-a-problem-fixtures/
     * @return file contents
     */
    public static String loadText(String fileName) {

        String path = FIXTURES_DIR + fileName;
        try (InputStream is = Thread.currentThread()
                .getContextClassLoader()
                .getResourceAsStream(path)) {
            if (is == null) {
                throw new IllegalArgumentException("Fixture not found: " + path);
            }
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException("Failed to load fixture: " + path, e);
        }
    }
}
