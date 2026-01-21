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

package app.krista.extensions.ai.studio_ai.solve_a_problem;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Converts JavaScript regex patterns to GraalVM-compatible string methods.
 * GraalVM's JavaScript engine has limited regex support, so this class converts
 * common regex patterns to equivalent split().join() chains.
 */
public class RegexToStringConverter {

    private static final Logger LOGGER = LoggerFactory.getLogger(RegexToStringConverter.class);

    /**
     * Convert all regex patterns in JavaScript code to GraalVM-compatible string methods.
     *
     * @param script The JavaScript code containing regex patterns
     * @return The script with regex patterns converted to string methods
     */
    public String convert(String script) {
        String converted = script;
        converted = convertNewRegExp(converted);
        converted = convertReplaceWithCharacterClassDoubleQuotes(converted);
        converted = convertReplaceWithCharacterClass(converted);
        converted = convertReplaceWithWord(converted);
        converted = convertReplaceWithSingleChar(converted);
        return converted;
    }

    /**
     * Convert .replace(/[chars]/g, 'replacement') to split().join() chain.
     * Example: .replace(/[£$]/g, '') → .split('£').join('').split('$').join('')
     */
    private String convertReplaceWithCharacterClass(String script) {
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile(
                "\\.replace\\(\\s*/\\[([^\\]]+)\\]/g\\s*,\\s*'([^']*)'\\s*\\)"
        );
        java.util.regex.Matcher matcher = pattern.matcher(script);
        StringBuffer result = new StringBuffer();
        while (matcher.find()) {
            String chars = matcher.group(1);
            String replacement = matcher.group(2);
            StringBuilder splitJoinChain = new StringBuilder();
            for (char c : chars.toCharArray()) {
                if (c == '\\') continue;
                splitJoinChain.append(".split('").append(c).append("').join('").append(replacement).append("')");
            }
            matcher.appendReplacement(result, java.util.regex.Matcher.quoteReplacement(splitJoinChain.toString()));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    /**
     * Convert .replace(/word/gi, 'replacement') to split().join() pattern.
     * Example: .replace(/USD/gi, '') → .split('USD').join('').split('usd').join('')
     */
    private String convertReplaceWithWord(String script) {
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile(
                "\\.replace\\(\\s*/([a-zA-Z]+)/gi?\\s*,\\s*'([^']*)'\\s*\\)"
        );
        java.util.regex.Matcher matcher = pattern.matcher(script);
        StringBuffer result = new StringBuffer();
        while (matcher.find()) {
            String word = matcher.group(1);
            String replacement = matcher.group(2);
            String splitJoinChain = ".split('" + word + "').join('" + replacement + "')" +
                    ".split('" + word.toLowerCase() + "').join('" + replacement + "')";
            matcher.appendReplacement(result, java.util.regex.Matcher.quoteReplacement(splitJoinChain));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    /**
     * Convert .replace(/char/g, 'replacement') to split().join() pattern.
     * Example: .replace(/,/g, '.') → .split(',').join('.')
     */
    private String convertReplaceWithSingleChar(String script) {
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile(
                "\\.replace\\(\\s*/([^/])/g\\s*,\\s*'([^']*)'\\s*\\)"
        );
        java.util.regex.Matcher matcher = pattern.matcher(script);
        StringBuffer result = new StringBuffer();
        while (matcher.find()) {
            String charToReplace = matcher.group(1);
            String replacement = matcher.group(2);
            String splitJoinChain = ".split('" + charToReplace + "').join('" + replacement + "')";
            matcher.appendReplacement(result, java.util.regex.Matcher.quoteReplacement(splitJoinChain));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    /**
     * Convert .replace(/[chars]/g, "replacement") with double quotes to split().join() pattern.
     */
    private String convertReplaceWithCharacterClassDoubleQuotes(String script) {
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile(
                "\\.replace\\(\\s*/\\[([^\\]]+)\\]/g\\s*,\\s*\"([^\"]*)\"\\s*\\)"
        );
        java.util.regex.Matcher matcher = pattern.matcher(script);
        StringBuffer result = new StringBuffer();
        while (matcher.find()) {
            String chars = matcher.group(1);
            String replacement = matcher.group(2);
            StringBuilder splitJoinChain = new StringBuilder();
            for (char c : chars.toCharArray()) {
                if (c == '\\') continue;
                splitJoinChain.append(".split('").append(c).append("').join('").append(replacement).append("')");
            }
            matcher.appendReplacement(result, java.util.regex.Matcher.quoteReplacement(splitJoinChain.toString()));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    /**
     * Convert new RegExp() constructor patterns to split().join() chains.
     */
    private String convertNewRegExp(String script) {
        if (!script.contains("new RegExp")) {
            return script;
        }
        LOGGER.warn("Script contains 'new RegExp()' - attempting conversion");
        String converted = script;
        converted = convertNewRegExpHtmlTags(converted);
        converted = convertNewRegExpCharacterClass(converted);
        converted = convertNewRegExpWord(converted);
        if (converted.contains("new RegExp")) {
            LOGGER.error("Script still contains 'new RegExp()' after conversion");
        }
        return converted;
    }

    private String convertNewRegExpHtmlTags(String script) {
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile(
                "\\.replace\\(\\s*new RegExp\\(['\"]<\\[\\^>\\]\\*>['\"]\\s*,\\s*['\"]g['\"]\\)\\s*,\\s*['\"]['\"]\\s*\\)"
        );
        if (pattern.matcher(script).find()) {
            LOGGER.error("Script contains HTML tag removal using new RegExp - too complex for conversion");
        }
        return script;
    }

    private String convertNewRegExpCharacterClass(String script) {
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile(
                "\\.replace\\(\\s*new RegExp\\(['\"]\\[([^\\]]+)\\]['\"]\\s*,\\s*['\"]g['\"]\\)\\s*,\\s*['\"]([^'\"]*)['\"]\\s*\\)"
        );
        java.util.regex.Matcher matcher = pattern.matcher(script);
        StringBuffer result = new StringBuffer();
        while (matcher.find()) {
            String chars = matcher.group(1);
            String replacement = matcher.group(2);
            StringBuilder splitJoinChain = new StringBuilder();
            for (char c : chars.toCharArray()) {
                if (c == '\\' || c == '^') continue;
                splitJoinChain.append(".split('").append(c).append("').join('").append(replacement).append("')");
            }
            LOGGER.info("Converted new RegExp('[{}]', 'g') to split/join chain", chars);
            matcher.appendReplacement(result, java.util.regex.Matcher.quoteReplacement(splitJoinChain.toString()));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    private String convertNewRegExpWord(String script) {
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile(
                "\\.replace\\(\\s*new RegExp\\(['\"]([a-zA-Z0-9]+)['\"]\\s*,\\s*['\"]gi?['\"]\\)\\s*,\\s*['\"]([^'\"]*)['\"]\\s*\\)"
        );
        java.util.regex.Matcher matcher = pattern.matcher(script);
        StringBuffer result = new StringBuffer();
        while (matcher.find()) {
            String word = matcher.group(1);
            String replacement = matcher.group(2);
            String splitJoinChain = ".split('" + word + "').join('" + replacement + "')" +
                    ".split('" + word.toLowerCase() + "').join('" + replacement + "')";
            LOGGER.info("Converted new RegExp('{}', 'gi') to split/join chain", word);
            matcher.appendReplacement(result, java.util.regex.Matcher.quoteReplacement(splitJoinChain));
        }
        matcher.appendTail(result);
        return result.toString();
    }
}

