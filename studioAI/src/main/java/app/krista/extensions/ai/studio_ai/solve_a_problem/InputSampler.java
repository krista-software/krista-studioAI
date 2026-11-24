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

import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.dto.InputVariable;
import app.krista.extensions.ai.studio_ai.utils.TokenCounter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

/**
 * Samples large list-type input variables to fit within a token budget.
 *
 * <p>When the total input exceeds the LLM context window, this sampler
 * produces a representative subset of list/table variables using spread
 * sampling (evenly-spaced indices with two randomised positions to catch
 * outliers). Non-list variables and small lists (≤ 10 items) are passed
 * through unchanged.
 *
 * <p>Multiple large lists share the token budget proportionally, based on
 * their estimated total token sizes.
 *
 * <p>This class is stateless; all methods are static.
 */
public class InputSampler {

    private static final Logger LOGGER = LoggerFactory.getLogger(InputSampler.class);

    private static final int LARGE_LIST_THRESHOLD = 10;
    private static final int MIN_SAMPLE_SIZE = 3;

    /** Maximum characters per field value after truncation. Shows enough pattern without full content. */
    private static final int MAX_FIELD_VALUE_LENGTH = 150;

    // Seed is fixed so repeated calls with identical input produce identical samples.
    private static final long RANDOM_SEED = 42L;

    // -------------------------------------------------------------------------
    // Public API
    // -------------------------------------------------------------------------

    /**
     * Carries the result of a sampling operation.
     *
     * @param sampledInputVariableMap  the input-variable map with large lists replaced by samples
     * @param totalItemCounts          original list sizes, keyed by variable name
     * @param sampleSize               the largest sample used (informational; useful for logging)
     */
    public record SampleResult(
            Map<String, Object> sampledInputVariableMap,
            Map<String, Integer> totalItemCounts,
            int sampleSize
    ) {
    }

    /**
     * Creates a sampled version of {@code inputVariableMap} using iterative halving.
     * Repeatedly halves the largest list until total tokens fit within budget.
     *
     * @param inputVariableMap  raw variable map (name → value)
     * @param inputVariableList variable descriptors carrying field-type metadata
     * @param tokenBudget       maximum tokens available for the entire variable payload
     * @param llmType           LLM provider constant (e.g. {@code Constants.CLAUDE})
     * @param sampleOffset      0 for first attempt, 1 for retry with different items
     * @return a {@link SampleResult} with the sampled map and auxiliary info
     */
    public static SampleResult createSample(
            Map<String, Object> inputVariableMap,
            List<InputVariable> inputVariableList,
            int tokenBudget,
            String llmType,
            int sampleOffset
    ) {

        Map<String, String> fieldTypeByName = buildFieldTypeIndex(inputVariableList);
        Set<String> fileListNames = buildFileListNames(inputVariableList);
        PartitionedVariables partitioned = partitionVariables(inputVariableMap, fieldTypeByName, fileListNames);

        int remainingBudget = tokenBudget - estimatePassThroughTokens(partitioned.passThroughEntries(), llmType);

        Map<String, Integer> totalItemCounts = new HashMap<>();
        for (Map.Entry<String, List<Object>> entry : partitioned.largeListEntries().entrySet()) {
            totalItemCounts.put(entry.getKey(), entry.getValue().size());
        }

        // Working copy of lists — will be iteratively halved
        Map<String, List<Object>> workingLists = new LinkedHashMap<>(partitioned.largeListEntries());

        // Iteratively halve the largest list until total fits in budget
        workingLists = iterativelyHalveUntilFits(workingLists, remainingBudget, llmType, sampleOffset);

        // Build final sampled map
        Map<String, Object> sampledMap = new LinkedHashMap<>(partitioned.passThroughEntries());
        int maxSampleUsed = 0;

        for (Map.Entry<String, List<Object>> entry : workingLists.entrySet()) {

            List<Object> sampled = entry.getValue();
            sampledMap.put(entry.getKey(), sampled);
            if (sampled.size() > maxSampleUsed) {
                maxSampleUsed = sampled.size();
            }
            LOGGER.info("InputSampler: variable='{}' totalItems={} sampledItems={} offset={}",
                    entry.getKey(), totalItemCounts.get(entry.getKey()), sampled.size(), sampleOffset);
        }

        return new SampleResult(sampledMap, totalItemCounts, maxSampleUsed);
    }

    // -------------------------------------------------------------------------
    // Partitioning helpers
    // -------------------------------------------------------------------------

    /**
     * Builds a name → fieldType lookup from the variable descriptor list.
     */
    private static Map<String, String> buildFieldTypeIndex(List<InputVariable> inputVariableList) {
        Map<String, String> index = new HashMap<>();
        for (InputVariable iv : inputVariableList) {
            AIContextVariable ctx = iv.getAiContextVariable();
            if (ctx != null && ctx.getName() != null && ctx.getFieldType() != null) {
                index.put(ctx.getName(), ctx.getFieldType().toLowerCase());
            }
        }
        return index;
    }

    /**
     * Holds the two partitions produced by {@link #partitionVariables}.
     *
     * @param passThroughEntries variables passed through unchanged
     * @param largeListEntries   large list variables that require sampling
     */
    private record PartitionedVariables(
            Map<String, Object> passThroughEntries,
            Map<String, List<Object>> largeListEntries
    ) {
    }

    /**
     * Separates the input map into pass-through entries and large-list entries.
     * A variable qualifies as a large list when its field type is "list" or
     * "table" AND its value is a {@link List} with more than
     * {@value #LARGE_LIST_THRESHOLD} items.
     */
    @SuppressWarnings("unchecked")
    private static PartitionedVariables partitionVariables(
            Map<String, Object> inputVariableMap,
            Map<String, String> fieldTypeByName,
            Set<String> fileListNames
    ) {

        Map<String, Object> passThrough = new LinkedHashMap<>();
        Map<String, List<Object>> largeLists = new LinkedHashMap<>();

        for (Map.Entry<String, Object> entry : inputVariableMap.entrySet()) {

            String name = entry.getKey();
            Object value = entry.getValue();
            String fieldType = fieldTypeByName.getOrDefault(name, "");

            if (isLargeList(fieldType, value) && !fileListNames.contains(name)) {
                largeLists.put(name, (List<Object>) value);
            } else {
                passThrough.put(name, value);
            }
        }

        return new PartitionedVariables(passThrough, largeLists);
    }

    /**
     * Returns {@code true} when the field type is list/table and the value
     * is a {@link List} exceeding the large-list threshold.
     */
    private static boolean isLargeList(String fieldType, Object value) {

        boolean isListType = "list".equals(fieldType) || "table".equals(fieldType);
        return isListType && (value instanceof List<?> list) && list.size() > LARGE_LIST_THRESHOLD;
    }

    /**
     * Builds a set of variable names whose sub-types include file or camera.
     * These lists cannot be sampled — scripts can't process image content,
     * and base64 images are too large per item for meaningful chunking.
     */
    private static Set<String> buildFileListNames(List<InputVariable> inputVariableList) {

        Set<String> names = new HashSet<>();
        for (InputVariable iv : inputVariableList) {

            AIContextVariable cv = iv.getAiContextVariable();
            if (cv == null || cv.getSubAIContextVariables() == null) {
                continue;
            }
            boolean hasFileSubType = cv.getSubAIContextVariables().stream().anyMatch(sub -> {

                String subType = sub.getFieldType();
                return "file".equalsIgnoreCase(subType) || "camera".equalsIgnoreCase(subType);
            });
            if (hasFileSubType && cv.getName() != null) {
                names.add(cv.getName());
            }
        }
        return names;
    }

    // -------------------------------------------------------------------------
    // Token estimation helpers
    // -------------------------------------------------------------------------

    /**
     * Estimates the total token cost of all pass-through entries combined.
     */
    private static int estimatePassThroughTokens(Map<String, Object> passThrough, String llmType) {
        int total = 0;
        for (Object value : passThrough.values()) {
            total += TokenCounter.estimateTokensForItem(value, llmType);
        }
        return total;
    }
    // -------------------------------------------------------------------------
    // Budget allocation
    // -------------------------------------------------------------------------

    /**
     * Allocates a proportional slice of {@code totalBudget} to one list based
     * on its share of the combined estimated token cost across all large lists.
     */
    /**
     * Iteratively halves the largest list until total token count fits within budget.
     * Each halving uses spread sampling with the given offset for diverse item selection.
     */
    private static Map<String, List<Object>> iterativelyHalveUntilFits(
            Map<String, List<Object>> lists, int budget, String llmType, int sampleOffset
    ) {

        Map<String, List<Object>> result = new LinkedHashMap<>(lists);
        int maxIterations = 20;

        for (int i = 0; i < maxIterations; i++) {

            int totalTokens = estimateTotalTokens(result, llmType);
            if (totalTokens <= budget) {
                LOGGER.info("InputSampler: fits in budget after {} iterations ({} tokens <= {} budget)",
                        i, totalTokens, budget);
                return result;
            }

            // Find the largest list by token count
            String largestName = findLargestList(result, llmType);
            if (largestName == null) {
                break;
            }

            List<Object> largestList = result.get(largestName);
            int targetSize = Math.max(largestList.size() / 2, MIN_SAMPLE_SIZE);

            LOGGER.debug("InputSampler: iteration {} — halving '{}' from {} to {} items",
                    i, largestName, largestList.size(), targetSize);

            result.put(largestName, selectSpreadItems(largestList, targetSize, sampleOffset));
        }

        LOGGER.warn("InputSampler: reached max iterations ({}), returning best effort", maxIterations);
        return result;
    }

    /**
     * Estimates total tokens across all lists.
     */
    private static int estimateTotalTokens(Map<String, List<Object>> lists, String llmType) {

        int total = 0;
        for (List<Object> items : lists.values()) {

            for (Object item : items) {
                total += TokenCounter.estimateTokensForItem(item, llmType);
            }
        }
        return total;
    }

    /**
     * Finds the list with the highest estimated token count.
     */
    private static String findLargestList(Map<String, List<Object>> lists, String llmType) {

        String largest = null;
        int maxTokens = 0;
        for (Map.Entry<String, List<Object>> entry : lists.entrySet()) {

            int tokens = 0;
            for (Object item : entry.getValue()) {
                tokens += TokenCounter.estimateTokensForItem(item, llmType);
            }
            if (tokens > maxTokens) {
                maxTokens = tokens;
                largest = entry.getKey();
            }
        }
        return largest;
    }

    /**
     * Selects targetSize items using spread sampling with offset.
     * offset=0: even indices [0, 2, 4...], offset=1: odd indices [1, 3, 5...]
     */
    private static List<Object> selectSpreadItems(List<Object> items, int targetSize, int offset) {

        int totalItems = items.size();
        if (targetSize >= totalItems) {
            return new ArrayList<>(items);
        }

        int[] indices = buildSpreadIndices(totalItems, targetSize, offset);
        return collectByIndices(items, indices);
    }

    // -------------------------------------------------------------------------
    // Spread-sampling core
    // -------------------------------------------------------------------------

    private static int[] buildSpreadIndices(int totalItems, int sampleSize, int offset) {

        if (sampleSize == 1) {
            return new int[]{Math.min(offset, totalItems - 1)};
        }

        int[] indices = computeEvenlySpacedIndices(totalItems, sampleSize);

        // Apply offset — shift all indices to get different items on retry
        if (offset > 0) {
            int step = Math.max(1, (totalItems - 1) / (sampleSize - 1));
            int shift = Math.min(offset, step - 1);
            for (int i = 0; i < indices.length; i++) {

                indices[i] = Math.min(indices[i] + shift, totalItems - 1);
            }
        }

        injectRandomIndices(indices, totalItems, sampleSize);
        indices[0] = offset > 0 ? Math.min(offset, totalItems - 1) : 0;
        indices[sampleSize - 1] = totalItems - 1;

        return deduplicateAndSort(indices);
    }

    /**
     * Fills an array with evenly-spaced indices between 0 and
     * {@code totalItems - 1} inclusive.
     */
    private static int[] computeEvenlySpacedIndices(int totalItems, int sampleSize) {
        int[] indices = new int[sampleSize];
        int step = (totalItems - 1) / (sampleSize - 1);
        for (int i = 0; i < sampleSize; i++) {
            indices[i] = i * step;
        }
        // Ensure the last index exactly reaches the end of the list.
        indices[sampleSize - 1] = totalItems - 1;
        return indices;
    }

    /**
     * Replaces positions 1 and {@code sampleSize - 2} with random indices
     * when {@code sampleSize > 4}. Uses a fixed seed for reproducibility.
     */
    private static void injectRandomIndices(int[] indices, int totalItems, int sampleSize) {
        if (sampleSize <= 4) {
            return;
        }
        Random random = new Random(RANDOM_SEED);
        indices[1] = random.nextInt(totalItems);
        indices[sampleSize - 2] = random.nextInt(totalItems);
    }

    /**
     * Removes duplicate indices and returns a sorted int array.
     */
    private static int[] deduplicateAndSort(int[] indices) {
        TreeSet<Integer> unique = new TreeSet<>();
        for (int idx : indices) {
            unique.add(idx);
        }
        return unique.stream().mapToInt(Integer::intValue).toArray();
    }

    /**
     * Collects items from {@code source} at each position in {@code indices}.
     */
    private static List<Object> collectByIndices(List<Object> source, int[] indices) {

        List<Object> result = new ArrayList<>(indices.length);
        for (int idx : indices) {
            result.add(source.get(idx));
        }
        return result;
    }

    // -------------------------------------------------------------------------
    // Field value truncation (fit more samples in the token budget)
    // -------------------------------------------------------------------------

    /**
     * Truncates long string values in each item to {@value #MAX_FIELD_VALUE_LENGTH} chars.
     * The LLM needs to see field names, types, and value patterns — not the full content.
     * This allows fitting significantly more sample items within the token budget.
     */
    @SuppressWarnings("unchecked")
    private static List<Object> truncateItems(List<Object> items) {

        List<Object> truncated = new ArrayList<>(items.size());
        for (Object item : items) {

            if (item instanceof Map<?, ?> map) {
                truncated.add(truncateMap((Map<String, Object>) map));
            } else {
                truncated.add(truncateValue(item));
            }
        }
        return truncated;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> truncateMap(Map<String, Object> map) {

        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : map.entrySet()) {

            Object value = entry.getValue();
            if (value instanceof Map<?, ?> nested) {
                result.put(entry.getKey(), truncateMap((Map<String, Object>) nested));
            } else {
                result.put(entry.getKey(), truncateValue(value));
            }
        }
        return result;
    }

    private static Object truncateValue(Object value) {

        if (value instanceof String str && str.length() > MAX_FIELD_VALUE_LENGTH) {
            return str.substring(0, MAX_FIELD_VALUE_LENGTH) + "...";
        }
        return value;
    }
}
