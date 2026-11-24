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

import app.krista.ksdk.workspace.Conversation;
import app.krista.ksdk.workspace.Topic;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Fuzzy intent-based search helper for workspace conversations.
 * Matches user queries against conversation names and topic names using
 * word-level scoring with typo tolerance (Levenshtein distance).
 *
 * <p>Scoring strategy per query word against target words:</p>
 * <ul>
 *   <li>Exact match (case-insensitive) = 1.0</li>
 *   <li>Prefix match (either direction) = 0.8</li>
 *   <li>Contains match = 0.6</li>
 *   <li>Levenshtein distance 1 = 0.7</li>
 *   <li>Levenshtein distance 2 = 0.5</li>
 * </ul>
 *
 * <p>Overall score = average of best per-word scores. Conversations with
 * score above {@code MATCH_THRESHOLD} are returned, sorted by score descending.</p>
 */
public class ConversationSearchHelper {

    private static final Logger LOGGER = LoggerFactory.getLogger(ConversationSearchHelper.class);

    private static final double MATCH_THRESHOLD = 0.4;
    private static final double SCORE_EXACT = 1.0;
    private static final double SCORE_PREFIX = 0.8;
    private static final double SCORE_LEVENSHTEIN_1 = 0.7;
    private static final double SCORE_CONTAINS = 0.6;
    private static final double SCORE_LEVENSHTEIN_2 = 0.5;

    private ConversationSearchHelper() {

        // Utility class — prevent instantiation
    }

    /**
     * Filters and scores conversations against a search query using fuzzy matching.
     * Excludes DRAFT conversations. Matches against both conversation name and topic name.
     * Logs workspace composition (LIVE, TEST, DRAFT counts) before filtering.
     *
     * @param conversations all workspace conversations
     * @param searchQuery   user's search query (may be partial, contain typos, or be empty)
     * @param limit         maximum number of results to return
     * @return scored and sorted list of matching conversations (non-DRAFT only),
     *         with a "totalMatches" metadata entry appended if results were truncated
     */
    public static List<Map<String, Object>> filterAndScore(Iterable<Conversation> conversations,
                                                            String searchQuery, int limit) {

        List<Conversation> live = new ArrayList<>();
        List<Conversation> test = new ArrayList<>();
        int draftCount = 0;

        for (Conversation conv : conversations) {

            Conversation.Mode mode = conv.getMode();
            if (mode == Conversation.Mode.DRAFT) {

                draftCount++;
            } else if (mode == Conversation.Mode.LIVE) {

                live.add(conv);
            } else if (mode == Conversation.Mode.TEST) {

                test.add(conv);
            }
        }

        LOGGER.info("Workspace conversations: {} LIVE, {} TEST, {} DRAFT",
                live.size(), test.size(), draftCount);

        List<Conversation> eligible = new ArrayList<>(live);
        eligible.addAll(test);

        String queryTrimmed = searchQuery != null ? searchQuery.trim() : "";

        if (queryTrimmed.isEmpty() || "all".equalsIgnoreCase(queryTrimmed)) {

            return collectWithoutScoring(eligible, limit);
        }

        return scoreAndCollect(eligible, queryTrimmed, limit);
    }

    /**
     * Returns up to {@code limit} conversations without scoring (used when no search query).
     * Appends "showing N of M" metadata if results were truncated.
     */
    private static List<Map<String, Object>> collectWithoutScoring(List<Conversation> eligible, int limit) {

        List<Map<String, Object>> results = new ArrayList<>();

        for (int i = 0; i < Math.min(eligible.size(), limit); i++) {

            results.add(buildEntry(eligible.get(i)));
        }

        appendTotalIfTruncated(results, eligible.size(), limit);
        return results;
    }

    /**
     * Scores each conversation against the query, filters by threshold,
     * sorts by score descending, and returns top results.
     */
    private static List<Map<String, Object>> scoreAndCollect(List<Conversation> eligible,
                                                              String query, int limit) {

        String[] queryWords = query.toLowerCase().split("\\s+");

        List<ScoredConversation> scored = new ArrayList<>();
        for (Conversation conv : eligible) {

            double score = calculateMatchScore(queryWords, conv);
            if (score >= MATCH_THRESHOLD) {

                scored.add(new ScoredConversation(conv, score));
            }
        }

        scored.sort((a, b) -> Double.compare(b.score, a.score));

        int totalMatches = scored.size();
        List<Map<String, Object>> results = scored.stream()
                .limit(limit)
                .map(sc -> buildEntry(sc.conversation))
                .collect(Collectors.toList());

        appendTotalIfTruncated(results, totalMatches, limit);
        return results;
    }

    /**
     * Calculates a match score for a conversation against the query words.
     * Matches against both conversation name and topic name.
     * Score = average of the best match score for each query word.
     *
     * @param queryWords  the user's search query split into lowercase words
     * @param conversation the conversation to score
     * @return match score between 0.0 and 1.0
     */
    private static double calculateMatchScore(String[] queryWords, Conversation conversation) {

        String convName = conversation.getConversationName();
        Topic topic = conversation.getTopic();
        String topicName = topic != null ? topic.getTopicName() : "";

        String[] targetWords = combineAndSplitWords(convName, topicName);

        double totalScore = 0.0;
        for (String queryWord : queryWords) {

            totalScore += bestWordMatchScore(queryWord, targetWords);
        }

        return totalScore / queryWords.length;
    }

    /**
     * Combines two strings and splits them into lowercase words.
     */
    private static String[] combineAndSplitWords(String name1, String name2) {

        String combined = ((name1 != null ? name1 : "") + " " + (name2 != null ? name2 : "")).toLowerCase().trim();
        return combined.isEmpty() ? new String[0] : combined.split("\\s+");
    }

    /**
     * Finds the best match score for a single query word against all target words.
     * Tries exact, prefix, contains, and Levenshtein matches in priority order.
     *
     * @param queryWord   a single lowercase query word
     * @param targetWords lowercase words from conversation name + topic name
     * @return best match score for this query word (0.0 if no match)
     */
    private static double bestWordMatchScore(String queryWord, String[] targetWords) {

        double bestScore = 0.0;

        for (String target : targetWords) {

            if (queryWord.equals(target)) {

                return SCORE_EXACT;
            }

            if (target.startsWith(queryWord) || queryWord.startsWith(target)) {

                bestScore = Math.max(bestScore, SCORE_PREFIX);
                continue;
            }

            if (target.contains(queryWord) || queryWord.contains(target)) {

                bestScore = Math.max(bestScore, SCORE_CONTAINS);
                continue;
            }

            int distance = levenshteinDistance(queryWord, target);
            if (distance == 1) {

                bestScore = Math.max(bestScore, SCORE_LEVENSHTEIN_1);
            } else if (distance == 2) {

                bestScore = Math.max(bestScore, SCORE_LEVENSHTEIN_2);
            }
        }

        return bestScore;
    }

    /**
     * Computes the Levenshtein edit distance between two strings.
     * Early-exits if the length difference alone exceeds 2 (max useful distance).
     *
     * @param a first string
     * @param b second string
     * @return minimum number of single-character edits to transform a into b
     */
    static int levenshteinDistance(String a, String b) {

        if (Math.abs(a.length() - b.length()) > 2) {

            return 3;
        }

        int[] prev = new int[b.length() + 1];
        int[] curr = new int[b.length() + 1];

        for (int j = 0; j <= b.length(); j++) {

            prev[j] = j;
        }

        for (int i = 1; i <= a.length(); i++) {

            curr[0] = i;
            for (int j = 1; j <= b.length(); j++) {

                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                curr[j] = Math.min(Math.min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }

            int[] temp = prev;
            prev = curr;
            curr = temp;
        }

        return prev[b.length()];
    }

    /**
     * Builds a conversation metadata map from a Conversation object.
     *
     * @param conversation the KSDK conversation
     * @return map with conversationId, conversationName, mode, topicId, topicName
     */
    private static Map<String, Object> buildEntry(Conversation conversation) {

        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("conversationId", conversation.getConversationId());
        entry.put("conversationName", conversation.getConversationName());
        entry.put("mode", conversation.getMode().name());

        Topic topic = conversation.getTopic();
        if (topic != null) {

            entry.put("topicId", topic.getTopicId());
            entry.put("topicName", topic.getTopicName());
        }

        return entry;
    }

    /**
     * If the total matches exceed the limit, appends a metadata entry
     * with "showing N of M" so the LLM can inform the user.
     */
    private static void appendTotalIfTruncated(List<Map<String, Object>> results, int total, int limit) {

        if (total > limit) {

            Map<String, Object> meta = new LinkedHashMap<>();
            meta.put("_meta", "showing " + results.size() + " of " + total + " matching conversations");
            results.add(meta);
            LOGGER.info("Conversation search results truncated: showing {} of {}", results.size() - 1, total);
        }
    }

    /**
     * Internal record to hold a conversation with its match score during sorting.
     */
    private record ScoredConversation(Conversation conversation, double score) {

    }
}
