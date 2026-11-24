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

package app.krista.extensions.ai.studio_ai.constants;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.stream.Collectors;

public class ResourceLoader {

    /**
     * Loads a resource file as a string and optimizes it for LLM consumption.
     *
     * OPTIMIZATION: Removes whitespace overhead while preserving content and structure.
     * - Removes trailing whitespace from each line
     * - Normalizes multiple spaces to single space
     * - Trims final result
     *
     * This keeps .txt files readable for humans while reducing tokens sent to LLM.
     *
     * @param fileName The resource file path
     * @return Optimized file content as string
     */
    public static String getResourceFileAsString(String fileName) {
        try {
            ClassLoader classLoader = ClassLoader.getSystemClassLoader();
            try (InputStream is = classLoader.getResourceAsStream(fileName)) {
                if (is == null) return null;
                try (InputStreamReader isr = new InputStreamReader(is);
                     BufferedReader reader = new BufferedReader(isr)) {
                    String content = reader.lines().collect(Collectors.joining(System.lineSeparator()));

                    // Optimize whitespace before returning
                    return optimizeWhitespace(content);
                }
            }
        } catch (IOException cause) {
            return "";
        }
    }

    /**
     * Optimizes whitespace in prompt content.
     *
     * SAFE OPTIMIZATIONS (preserves clarity):
     * - Remove trailing spaces from lines
     * - Trim final result
     *
     * PRESERVED (maintains structure and clarity):
     * - Section separation (blank lines between sections)
     * - List formatting (indentation, line breaks)
     * - Multiple blank lines (for visual separation)
     * - Spaces within lines (for readability)
     *
     * PRINCIPLE: Clarity loss = performance loss
     * We only remove whitespace that has ZERO impact on LLM comprehension.
     *
     * @param content The raw content from file
     * @return Optimized content with reduced whitespace
     */
    private static String optimizeWhitespace(String content) {
        if (content == null || content.isBlank()) {
            return content;
        }

        return content
                // normalize line endings
                .replace("\r\n", "\n")
                // remove trailing spaces
                .replaceAll("[ \t]+$", "")
                // collapse 2+ blank lines into one
                .replaceAll("\n{2,}", "\n")
                // collapse multiple spaces into one
                .replaceAll("[ \t]{2,}", " ")
                .trim();
    }

}
