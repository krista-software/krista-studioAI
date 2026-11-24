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

package app.krista.extensions.ai.studio_ai.utils;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Compresses a dynamic field-type schema map into a compact prompt string
 * to minimize LLM token usage.
 *
 * Input:  Map<String, Map<String, String>>  — fieldType → (attrName → attrType)
 * Output: compact multi-line string
 */
public class FieldSchemaCompressor {

    public static String compress(Map<String, Map<String, String>> schema) {
        return compress(schema, Collections.emptySet());
    }

    public static String compress(Map<String, Map<String, String>> schema, Set<String> skipTypes) {
        if (schema == null || schema.isEmpty()) return "";

        // Filter out skipped types
        schema = schema.entrySet().stream()
                .filter(e -> !skipTypes.contains(e.getKey()))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue,
                        (a, b) -> a, LinkedHashMap::new));

        // 1. Find attributes common to ALL types
        Set<String> commonAttrs = findCommonAttrs(schema);

        // 2. Build a "signature → [types]" map (excluding common attrs)
        Map<String, List<String>> signatureGroups = groupBySignature(schema, commonAttrs);

        StringBuilder sb = new StringBuilder();

        // 3. Emit common attrs once
        if (!commonAttrs.isEmpty()) {
            sb.append("**Common attrs (all types):** ");
            sb.append(formatAttrs(commonAttrs, firstTypeAttrs(schema, commonAttrs)));
            sb.append("\n\n");
        }

        // 4. Emit each group
        for (Map.Entry<String, List<String>> entry : signatureGroups.entrySet()) {
            String signature = entry.getKey();
            List<String> types = entry.getValue();

            // Sort types alphabetically for determinism
            Collections.sort(types);

            sb.append("`").append(String.join(", ", types)).append("`");

            if (!signature.isBlank()) {
                // Reconstruct attr map from signature to get types for formatting
                Map<String, String> attrsForGroup = getAttrsForSignature(schema, types.get(0), commonAttrs);
                sb.append(": ").append(formatAttrs(attrsForGroup.keySet(), attrsForGroup));
            } else {
                sb.append(": *(common attrs only)*");
            }
            sb.append("\n");
        }

        return sb.toString().trim();
    }

    // ── Helpers ─────────────────────────────────────────────────────────────

    /** Attrs present in every field type */
    private static Set<String> findCommonAttrs(Map<String, Map<String, String>> schema) {
        Iterator<Map<String, String>> it = schema.values().iterator();
        if (!it.hasNext()) return Collections.emptySet();

        Set<String> common = new LinkedHashSet<>(it.next().keySet());
        while (it.hasNext()) {
            common.retainAll(it.next().keySet());
        }
        return common;
    }

    /** Group field types by their non-common attribute signature */
    private static Map<String, List<String>> groupBySignature(
            Map<String, Map<String, String>> schema, Set<String> commonAttrs) {

        Map<String, List<String>> groups = new LinkedHashMap<>();

        for (Map.Entry<String, Map<String, String>> entry : schema.entrySet()) {
            String typeName = entry.getKey();
            Map<String, String> attrs = entry.getValue();

            // Signature is just the attr names (no types)
            String sig = attrs.keySet().stream()
                    .filter(a -> !commonAttrs.contains(a))
                    .collect(Collectors.joining(","));

            groups.computeIfAbsent(sig, k -> new ArrayList<>()).add(typeName);
        }

        return groups;
    }

    /** Get non-common attrs for a given type */
    private static Map<String, String> getAttrsForSignature(
            Map<String, Map<String, String>> schema, String typeName, Set<String> commonAttrs) {

        Map<String, String> result = new LinkedHashMap<>();
        Map<String, String> all = schema.getOrDefault(typeName, Collections.emptyMap());
        for (Map.Entry<String, String> e : all.entrySet()) {
            if (!commonAttrs.contains(e.getKey())) {
                result.put(e.getKey(), e.getValue());
            }
        }
        return result;
    }

    /** Format a set of attr names as a comma-separated list (no types) */
    private static String formatAttrs(Set<String> attrNames, Map<String, String> ignored) {
        return String.join(", ", attrNames);
    }

    /** Pull attr names from the first type for common attr formatting */
    private static Map<String, String> firstTypeAttrs(
            Map<String, Map<String, String>> schema, Set<String> attrNames) {
        // Value map unused now, but kept for signature compatibility
        Map<String, String> result = new LinkedHashMap<>();
        for (String a : attrNames) result.put(a, "");
        return result;
    }
}