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

package app.krista.extensions.ai.studio_ai.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Tiered conversation name matcher for filtering pre-loaded conversations against a user query.
 *
 * <p>Matching is performed in six tiers of decreasing strictness. Tier 1 (exact match) returns
 * immediately — an exact name is unambiguous. Tiers 2–6 all run in full and their results
 * are unioned, so no possible match is ever missed. If no tier produces a match, an empty
 * list is returned so the LLM can inform the user and ask them to clarify.</p>
 *
 * <p>Tiers (in order):</p>
 * <ol>
 *   <li>Exact full-name match (case-insensitive)</li>
 *   <li>Full name starts with query</li>
 *   <li>Full name contains query (substring) — catches abbreviations like "config" → "Save Configuration MS"</li>
 *   <li>Any query word exactly matches any name word</li>
 *   <li>Any name word starts with any query word (≥ 5 chars)</li>
 *   <li>Fuzzy per-word match using OSA (Damerau-Levenshtein) distance — catches typos and transpositions like "tabel" → "Table"</li>
 * </ol>
 *
 * <p>For topic-based filtering (when the user explicitly asks for conversations in a specific topic),
 * use {@link #filterByTopic(String, List)} instead. The two methods are intentionally separate —
 * name search never falls back to topic search, and topic search never falls back to name search.</p>
 *
 * <p>Edit-distance thresholds by word length:
 * 1–3 chars → 0 (no fuzzy), 4–6 chars → 1, 7+ chars → 2.</p>
 */
public final class ConversationMatcher {

    private static final Logger LOGGER = LoggerFactory.getLogger(ConversationMatcher.class);

    /**
     * Minimum query-word length for tier 5 prefix matching.
     * Set to 5 to avoid short generic words like "conv", "get", "the" falsely
     * prefix-matching long name words (e.g. "conv" → "conversation1").
     * Short abbreviations of 3–4 chars are already handled by tier 3 (full-name contains).
     */
    private static final int MIN_WORD_LENGTH_FOR_PREFIX = 5;

    /** Minimum word length required to apply fuzzy (edit-distance) matching. */
    private static final int MIN_WORD_LENGTH_FOR_FUZZY = 4;

    private ConversationMatcher() {
        // Utility class — no instances.
    }

    /**
     * Filters the given conversation list against the user's search query using tiered matching.
     *
     * <p>Passing {@code "all"} or a blank query bypasses filtering and returns the full list.
     * Each conversation map is expected to contain at least a {@code "conversationName"} key.</p>
     *
     * <p>Tier 1 (exact match) returns immediately — an exact name is unambiguous.
     * Tiers 2–6 all run in full and their results are unioned, so no possible match is
     * missed due to early exit. The LLM receives the complete relevant set and can ask
     * the user to choose if multiple conversations match.</p>
     *
     * @param query         the user's search term (conversation name or partial name)
     * @param conversations the full list of available conversations, each as a property map
     * @return filtered list — never null; empty list if nothing matched (LLM will ask user to clarify)
     */
    public static List<Map<String, Object>> filter(String query,
                                                    List<Map<String, Object>> conversations) {

        if (conversations == null || conversations.isEmpty()) {
            return new ArrayList<>();
        }

        if (query == null || query.isBlank() || "all".equalsIgnoreCase(query.trim())) {
            LOGGER.info("ConversationMatcher: returning all {} conversations (query='{}')",
                    conversations.size(), query);
            return conversations;
        }

        String normalised = query.trim().toLowerCase();
        List<String> queryWords = tokenize(normalised);

        // Tier 1: exact — return immediately, result is unambiguous
        List<Map<String, Object>> exact = matchExact(normalised, conversations);
        if (!exact.isEmpty()) {
            LOGGER.info("ConversationMatcher: tier 1 (exact) matched {} result(s) for '{}'",
                    exact.size(), query);
            return exact;
        }

        // Tiers 2–6: run all, union results so no match is missed
        List<Map<String, Object>> results = unionTiers2To6(normalised, queryWords, conversations);
        if (!results.isEmpty()) {
            LOGGER.info("ConversationMatcher: tiers 2-6 matched {} result(s) for '{}'",
                    results.size(), query);
            return results;
        }

        LOGGER.info("ConversationMatcher: no tier matched query '{}' — returning empty list, LLM will ask user to clarify",
                query);
        return new ArrayList<>();
    }

    /**
     * Runs tiers 2 through 6 against all conversations and returns the deduplicated union
     * of every match found. Preserves insertion order (tier 2 results first, then tier 3, etc.).
     * Using a union ensures that a match found only in a lower-priority tier is never missed
     * because a different conversation happened to match a higher-priority tier first.
     *
     * @param normalised    the lowercased, trimmed query string
     * @param queryWords    tokenized query words
     * @param conversations the full list of conversations to search
     * @return deduplicated union of all tier 2–6 matches, never null
     */
    private static List<Map<String, Object>> unionTiers2To6(String normalised,
                                                             List<String> queryWords,
                                                             List<Map<String, Object>> conversations) {

        // LinkedHashMap preserves insertion order while deduplicating by conversation name
        LinkedHashMap<String, Map<String, Object>> seen = new LinkedHashMap<>();
        addToUnion(seen, matchStartsWith(normalised, conversations));
        addToUnion(seen, matchContains(normalised, conversations));
        addToUnion(seen, matchWordExact(queryWords, conversations));
        addToUnion(seen, matchWordPrefix(queryWords, conversations));
        addToUnion(seen, matchWordFuzzy(queryWords, conversations));
        return new ArrayList<>(seen.values());
    }

    /**
     * Adds conversations from {@code matches} into the union map, keyed by normalised name.
     * Existing entries are not overwritten, preserving the priority of earlier tiers.
     *
     * @param union   the accumulator map (name → conversation)
     * @param matches the list of matches to add
     */
    private static void addToUnion(LinkedHashMap<String, Map<String, Object>> union,
                                    List<Map<String, Object>> matches) {

        for (Map<String, Object> conv : matches) {
            union.putIfAbsent(getName(conv), conv);
        }
    }

    // -----------------------------------------------------------------------
    // Tier 1 — exact full-name match
    // -----------------------------------------------------------------------

    /**
     * Returns conversations whose full name is an exact case-insensitive match for the query.
     */
    private static List<Map<String, Object>> matchExact(String normalisedQuery,
                                                         List<Map<String, Object>> conversations) {

        return conversations.stream()
                .filter(c -> normalisedQuery.equals(getName(c)))
                .collect(Collectors.toList());
    }

    // -----------------------------------------------------------------------
    // Tier 2 — full name starts with query
    // -----------------------------------------------------------------------

    /**
     * Returns conversations whose full name starts with the query string.
     */
    private static List<Map<String, Object>> matchStartsWith(String normalisedQuery,
                                                              List<Map<String, Object>> conversations) {

        return conversations.stream()
                .filter(c -> getName(c).startsWith(normalisedQuery))
                .collect(Collectors.toList());
    }

    // -----------------------------------------------------------------------
    // Tier 3 — full name contains query as substring
    // -----------------------------------------------------------------------

    /**
     * Returns conversations whose full name contains the query as a substring.
     * This tier catches abbreviations such as {@code "config"} matching {@code "Save Configuration MS"}.
     */
    private static List<Map<String, Object>> matchContains(String normalisedQuery,
                                                            List<Map<String, Object>> conversations) {

        return conversations.stream()
                .filter(c -> getName(c).contains(normalisedQuery))
                .collect(Collectors.toList());
    }

    // -----------------------------------------------------------------------
    // Tier 4 — word-level exact match
    // -----------------------------------------------------------------------

    /**
     * Returns conversations where at least one query word exactly matches at least one word
     * in the conversation name (case-insensitive).
     */
    private static List<Map<String, Object>> matchWordExact(List<String> queryWords,
                                                             List<Map<String, Object>> conversations) {

        return conversations.stream()
                .filter(c -> hasWordExactMatch(queryWords, tokenize(getName(c))))
                .collect(Collectors.toList());
    }

    private static boolean hasWordExactMatch(List<String> queryWords, List<String> nameWords) {

        for (String qw : queryWords) {
            for (String nw : nameWords) {
                if (qw.equals(nw)) return true;
            }
        }
        return false;
    }

    // -----------------------------------------------------------------------
    // Tier 5 — word-level prefix match
    // -----------------------------------------------------------------------

    /**
     * Returns conversations where any name word starts with any query word (minimum
     * {@value #MIN_WORD_LENGTH_FOR_PREFIX} characters). Catches partial words where
     * the user typed the beginning of a longer word. The higher minimum prevents short
     * generic words (e.g. "conv", "get") from falsely anchoring to long name words.
     */
    private static List<Map<String, Object>> matchWordPrefix(List<String> queryWords,
                                                              List<Map<String, Object>> conversations) {

        return conversations.stream()
                .filter(c -> hasWordPrefixMatch(queryWords, tokenize(getName(c))))
                .collect(Collectors.toList());
    }

    private static boolean hasWordPrefixMatch(List<String> queryWords, List<String> nameWords) {

        for (String qw : queryWords) {
            if (qw.length() < MIN_WORD_LENGTH_FOR_PREFIX) continue;
            for (String nw : nameWords) {
                if (nw.startsWith(qw) && !nw.equals(qw)) return true;
            }
        }
        return false;
    }

    // -----------------------------------------------------------------------
    // Tier 6 — fuzzy word match (OSA / Damerau-Levenshtein distance)
    // -----------------------------------------------------------------------

    /**
     * Returns conversations where any query word is within the allowed edit distance of
     * any word in the conversation name. Only query words of at least {@value #MIN_WORD_LENGTH_FOR_FUZZY}
     * characters are considered, to avoid false positives on short tokens.
     *
     * <p>Distance thresholds: 4–6 chars → 1 edit; 7+ chars → 2 edits.</p>
     */
    private static List<Map<String, Object>> matchWordFuzzy(List<String> queryWords,
                                                             List<Map<String, Object>> conversations) {

        return conversations.stream()
                .filter(c -> hasWordFuzzyMatch(queryWords, tokenize(getName(c))))
                .collect(Collectors.toList());
    }

    private static boolean hasWordFuzzyMatch(List<String> queryWords, List<String> nameWords) {

        for (String qw : queryWords) {
            if (qw.length() < MIN_WORD_LENGTH_FOR_FUZZY) continue;
            int threshold = fuzzyThreshold(qw.length());
            for (String nw : nameWords) {
                if (editDistance(qw, nw) <= threshold) return true;
            }
        }
        return false;
    }

    // -----------------------------------------------------------------------
    // Topic-based filtering (separate entry point — not part of name search)
    // -----------------------------------------------------------------------

    /**
     * Filters conversations by topic name. Use this when the user explicitly asks for
     * conversations in a specific topic (e.g. "show me all convs in the Bugs topic").
     *
     * <p>This method is intentionally separate from {@link #filter(String, List)}.
     * Name search never falls back to topic search and vice versa — the LLM decides
     * which mode to use based on what the user asked for.</p>
     *
     * <p>Passing {@code "all"} or a blank query returns the full list.
     * When the topic name matches, ALL conversations from that topic are returned
     * regardless of their individual names.</p>
     *
     * <p>Topic name matching applies the same tiered logic as name matching:
     * exact → starts-with → contains → word-exact → word-prefix → fuzzy.</p>
     *
     * @param topicQuery    the topic name to search for (partial names and typos supported)
     * @param conversations the full list of available conversations, each as a property map
     * @return all conversations belonging to any topic whose name matched the query;
     *         empty list if no topic matched (LLM will ask user to clarify)
     */
    public static List<Map<String, Object>> filterByTopic(String topicQuery,
                                                           List<Map<String, Object>> conversations) {

        if (conversations == null || conversations.isEmpty()) {
            return new ArrayList<>();
        }

        if (topicQuery == null || topicQuery.isBlank() || "all".equalsIgnoreCase(topicQuery.trim())) {
            LOGGER.info("ConversationMatcher.filterByTopic: returning all {} conversations (query='{}')",
                    conversations.size(), topicQuery);
            return conversations;
        }

        String normalised = topicQuery.trim().toLowerCase();
        List<String> queryWords = tokenize(normalised);

        Set<String> matchedTopics = new HashSet<>();
        for (Map<String, Object> conv : conversations) {
            String topicName = getTopicName(conv);
            if (!topicName.isEmpty() && isTopicMatch(normalised, queryWords, topicName)) {
                matchedTopics.add(topicName);
            }
        }

        if (matchedTopics.isEmpty()) {
            LOGGER.info("ConversationMatcher.filterByTopic: no topic matched query '{}' — returning empty list",
                    topicQuery);
            return new ArrayList<>();
        }

        List<Map<String, Object>> results = new ArrayList<>();
        for (Map<String, Object> conv : conversations) {
            if (matchedTopics.contains(getTopicName(conv))) {
                results.add(conv);
            }
        }
        LOGGER.info("ConversationMatcher.filterByTopic: matched topic(s) {} for query '{}', returning {} conversation(s)",
                matchedTopics, topicQuery, results.size());
        return results;
    }

    /**
     * Returns {@code true} if the given topic name matches the query under any of the
     * six tiers (exact, starts-with, contains, word-exact, word-prefix, fuzzy).
     *
     * @param normalisedQuery lowercased, trimmed query string
     * @param queryWords      tokenized query words
     * @param topicName       lowercased topic name to test
     * @return true if any tier produces a match
     */
    private static boolean isTopicMatch(String normalisedQuery, List<String> queryWords, String topicName) {

        if (normalisedQuery.equals(topicName)) return true;
        if (topicName.startsWith(normalisedQuery)) return true;
        if (topicName.contains(normalisedQuery)) return true;
        List<String> topicWords = tokenize(topicName);
        return hasWordExactMatch(queryWords, topicWords)
                || hasWordPrefixMatch(queryWords, topicWords)
                || hasWordFuzzyMatch(queryWords, topicWords);
    }

    /**
     * Extracts and normalises the {@code topicName} field from a conversation map.
     * Returns an empty string if the field is absent or null.
     *
     * @param conversation the conversation property map
     * @return lowercase topic name, never null
     */
    private static String getTopicName(Map<String, Object> conversation) {

        Object name = conversation.get("topicName");
        return name != null ? name.toString().toLowerCase() : "";
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    /**
     * Returns the allowed OSA edit distance for a word of the given length.
     * Short words are held to a stricter threshold to avoid false positives.
     *
     * @param length the length of the word being compared
     * @return maximum allowed OSA edit distance (0, 1, or 2)
     */
    private static int fuzzyThreshold(int length) {

        if (length <= 3) return 0;
        if (length <= 6) return 1;
        return 2;
    }

    /**
     * Extracts and normalises the {@code conversationName} field from a conversation map.
     * Returns an empty string if the field is absent or null.
     *
     * @param conversation the conversation property map
     * @return lowercase conversation name, never null
     */
    private static String getName(Map<String, Object> conversation) {

        Object name = conversation.get("conversationName");
        return name != null ? name.toString().toLowerCase() : "";
    }

    /**
     * Splits a normalised (lowercase) string into word tokens, filtering out blank entries.
     * Splits on whitespace and non-alphanumeric characters.
     *
     * @param text the text to tokenize
     * @return list of non-blank word tokens
     */
    private static List<String> tokenize(String text) {

        if (text == null || text.isBlank()) return new ArrayList<>();
        return Arrays.stream(text.split("[\\s\\W]+"))
                .filter(t -> !t.isBlank())
                .collect(Collectors.toList());
    }

    /**
     * Computes the Optimal String Alignment (OSA) distance between two strings —
     * a variant of Damerau-Levenshtein that counts transpositions of adjacent characters
     * as a single edit. This correctly handles common keyboard typos such as
     * {@code "tabel"} → {@code "table"} (transposition of 'e' and 'l'), which standard
     * Levenshtein scores as distance 2 instead of the intuitive 1.
     *
     * <p>Supported edit operations: insert, delete, substitute, transpose (adjacent chars).
     * Time complexity: O(m × n).</p>
     *
     * @return minimum OSA edit distance to transform {@code a} into {@code b}
     */
    static int editDistance(String source, String target) {

        int sourceLen = source.length();
        int targetLen = target.length();
        int[][] costs = new int[sourceLen + 1][targetLen + 1];

        for (int row = 0; row <= sourceLen; row++) costs[row][0] = row;
        for (int col = 0; col <= targetLen; col++) costs[0][col] = col;

        for (int row = 1; row <= sourceLen; row++) {
            for (int col = 1; col <= targetLen; col++) {
                if (source.charAt(row - 1) == target.charAt(col - 1)) {
                    costs[row][col] = costs[row - 1][col - 1];
                } else {
                    costs[row][col] = 1 + Math.min(costs[row - 1][col - 1],
                            Math.min(costs[row - 1][col], costs[row][col - 1]));
                }
                // OSA extension: transposition of adjacent characters counts as one edit.
                // Detects swaps like "tabel" → "table" (e↔l) that standard Levenshtein scores as 2.
                // Guard must be checked BEFORE accessing charAt(row-2) / charAt(col-2) to avoid
                // StringIndexOutOfBoundsException at the first loop iteration (row=1, col=1).
                if (row > 1 && col > 1) {
                    boolean sourceCharsSwapped = source.charAt(row - 1) == target.charAt(col - 2)
                            && source.charAt(row - 2) == target.charAt(col - 1);
                    if (sourceCharsSwapped) {
                        costs[row][col] = Math.min(costs[row][col], costs[row - 2][col - 2] + 1);
                    }
                }
            }
        }
        return costs[sourceLen][targetLen];
    }
}
