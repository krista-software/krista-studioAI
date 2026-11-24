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

package app.krista.extensions.ai.studio_ai.validation;

import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Validates context variable default assignments in Phase 2 LLM output.
 * Works with structured JSON — no regex needed.
 *
 * <p>When the LLM returns a variable with {@code defaultValueType: "CONTEXT_VARIABLE"},
 * this validator checks:
 * <ol>
 *   <li>The referenced variable exists in context (fuzzy name match)</li>
 *   <li>The variable's type is compatible with the target field's type</li>
 * </ol>
 *
 * <p>If validation fails, the invalid default is removed (set to null) so the
 * step builder proceeds without a broken default value.
 *
 * <p>Thread-safe: all methods are stateless.
 */
public final class VariableDefaultValidator {

    private static final Logger LOGGER = LoggerFactory.getLogger(VariableDefaultValidator.class);

    private static final String CONTEXT_VARIABLE = "CONTEXT_VARIABLE";

    private static final Set<String> TEXT_LIKE = Set.of(
            "Text", "Paragraph", "ProperNoun", "Person", "Identifier",
            "RichText", "Email", "Street", "Street2", "City", "State",
            "PostalCode", "Country"
    );

    // Numeric group: all accept Double values. Rating is EXCLUDED — it is constrained to 1-5
    // and can only be assigned to/from Rating itself.
    private static final Set<String> NUMERIC = Set.of(
            "Number", "Calculation", "Currency", "Percentage", "Unit"
    );

    // PickList and Checkboxes are multi-select — mutually compatible.
    // PickOne is single-select and is NOT in this group (only compatible with itself).
    private static final Set<String> PICKLIST_GROUP = Set.of("PickList", "Checkboxes");

    // Fixed predefined subfields for complex types that do NOT carry explicit subAIContextVariables.
    // When a dot-path walks into one of these types, the next segment is resolved via this map.
    // Keys are the parent complex type; values map subfield name → subfield type.
    private static final Map<String, Map<String, String>> FIXED_SUBFIELDS = Map.of(
            "Address", Map.of(
                    "street", "Text",
                    "street2", "Text",
                    "city", "Text",
                    "state", "Text",
                    "country", "Text",
                    "postalCode", "Text"
            ),
            "Location", Map.of(
                    "latitude", "Number",
                    "longitude", "Number",
                    "address", "Text"
            ),
            "DateRange", Map.of(
                    "from", "Date",
                    "to", "Date"
            ),
            "DateTimeRange", Map.of(
                    "from", "DateTime",
                    "to", "DateTime"
            ),
            "Phone", Map.of(
                    "countryCode", "Number",
                    "nationalNumber", "Number"
            )
    );

    private VariableDefaultValidator() {
    }

    // -------------------------------------------------------------------------
    // Public API
    // -------------------------------------------------------------------------

    /**
     * Validates and auto-corrects variable default assignments in the Phase 2
     * LLM response. Iterates over the {@code variables} array and for each
     * entry with {@code defaultValueType: "CONTEXT_VARIABLE"}:
     * <ul>
     *   <li>Looks up {@code defaultValue} in context variables (fuzzy match)</li>
     *   <li>Checks type compatibility between the context variable and {@code dataType}</li>
     *   <li>If not found or incompatible → sets {@code defaultValue} and
     *       {@code defaultValueType} to null (removes the broken default)</li>
     * </ul>
     *
     * @param llmResponse      the parsed Phase 2 LLM response map
     * @param contextVariables the available context variables
     * @return number of defaults that were removed due to validation failure
     */
    @SuppressWarnings("unchecked")
    public static int validateAndCorrect(Map<String, Object> llmResponse,
                                         List<AIContextVariable> contextVariables) {

        // Non-blocking: any failure falls through to "validation skipped" without affecting step generation
        try {
            if (llmResponse == null || contextVariables == null || contextVariables.isEmpty()) {
                return 0;
            }

            Object variablesObj = llmResponse.get("variables");
            if (!(variablesObj instanceof List<?>)) {
                return 0;
            }

            List<Map<String, Object>> variables;
            try {
                variables = (List<Map<String, Object>>) variablesObj;
            } catch (ClassCastException e) {
                LOGGER.debug("Variables field has unexpected shape — skipping validation: {}", e.getMessage());
                return 0;
            }

            if (variables.isEmpty()) {
                return 0;
            }

            int removedCount = 0;

            for (Map<String, Object> variable : variables) {
                try {
                    if (isContextVariableDefault(variable)) {
                        boolean removed = validateAndCorrectSingle(variable, contextVariables);
                        if (removed) {
                            removedCount++;
                        }
                    }
                } catch (Exception e) {
                    // Skip this variable, continue with others
                    LOGGER.debug("Skipping validation for variable due to error: {}", e.getMessage());
                }
            }

            if (removedCount > 0) {
                LOGGER.info("Variable default validation: removed {} incompatible/missing default(s)", removedCount);
            }

            return removedCount;

        } catch (Exception e) {
            // Defense in depth: never let validation break the step generation flow
            LOGGER.warn("Variable default validation failed unexpectedly — skipping: {}", e.getMessage());
            return 0;
        }
    }

    // -------------------------------------------------------------------------
    // Single variable validation
    // -------------------------------------------------------------------------

    private static boolean isContextVariableDefault(Map<String, Object> variable) {

        Object valueType = variable.get("defaultValueType");
        Object defaultValue = variable.get("defaultValue");
        return CONTEXT_VARIABLE.equals(String.valueOf(valueType)) && defaultValue != null;
    }

    private static boolean validateAndCorrectSingle(Map<String, Object> variable,
                                                    List<AIContextVariable> contextVariables) {

        String fieldName = (String) variable.get("name");
        String targetType = (String) variable.get("dataType");
        String defaultValueName = String.valueOf(variable.get("defaultValue"));

        LOGGER.debug("Validating default: field='{}' ({}), defaultValue='{}' (CONTEXT_VARIABLE)",
                fieldName, targetType, defaultValueName);

        // Step 1: Find the variable by name
        MatchResult match = findVariableByName(defaultValueName, contextVariables);

        if (match == null) {
            LOGGER.warn("Default variable '{}' for field '{}' not found in context — removing default",
                    defaultValueName, fieldName);
            removeDefault(variable);
            return true;
        }

        // Step 2: Check type compatibility
        String sourceType = match.variable().getFieldType();

        if (targetType != null && !isTypeCompatible(sourceType, targetType)) {
            LOGGER.warn("Default variable '{}' ({}) is not compatible with field '{}' ({}) — removing default",
                    match.dotPath(), sourceType, fieldName, targetType);
            removeDefault(variable);
            return true;
        }

        LOGGER.debug("Default validated: '{}' ({}) is compatible with '{}' ({})",
                match.dotPath(), sourceType, fieldName, targetType);
        return false;
    }

    private static void removeDefault(Map<String, Object> variable) {

        variable.put("defaultValue", null);
        variable.put("defaultValueType", null);
    }

    // -------------------------------------------------------------------------
    // Fuzzy variable lookup
    // -------------------------------------------------------------------------

    /** Holds the matched variable and its full dot-path. */
    public record MatchResult(AIContextVariable variable, String dotPath) {
    }

    /**
     * Searches for a variable by name using fuzzy matching rules.
     *
     * <p>If the name contains dots (e.g. "student details.name"), it is treated
     * as a dot-path and resolved segment-by-segment: first segment must match a
     * top-level variable, subsequent segments must match subfields. This ensures
     * we resolve to the LEAF (e.g. Text subfield "name") not the parent
     * (e.g. MultiField "student details").
     *
     * <p>If the name has no dots, falls back to full fuzzy search across all
     * levels (top-level exact → top-level contains → subfield exact → subfield contains).
     */
    public static MatchResult findVariableByName(String name, List<AIContextVariable> contextVariables) {

        if (name == null || contextVariables == null) {
            return null;
        }

        if (name.contains(".")) {
            return resolveDotPath(name, contextVariables);
        }

        return fuzzySearchAllLevels(name, contextVariables);
    }

    /**
     * Resolves a dot-path like "student details.name" by walking the context
     * variable tree segment by segment. Each segment is matched with fuzzy
     * (normalized) equality against variable/subfield names.
     */
    private static MatchResult resolveDotPath(String dottedName, List<AIContextVariable> contextVariables) {

        String[] segments = dottedName.split("\\.");
        if (segments.length == 0) {
            return null;
        }

        // Resolve first segment at top level
        AIContextVariable current = findByNormalizedName(segments[0], contextVariables);
        if (current == null) {
            return null;
        }

        StringBuilder path = new StringBuilder(current.getName());

        // Walk remaining segments through subfields (explicit or predefined for fixed complex types)
        for (int i = 1; i < segments.length; i++) {
            List<AIContextVariable> subs = current.getSubAIContextVariables();
            AIContextVariable next = null;

            if (subs != null && !subs.isEmpty()) {
                next = findByNormalizedName(segments[i], subs);
            }

            // If not found via explicit subAIContextVariables, consult fixed-subfield map for complex types
            if (next == null) {
                next = findInFixedSubfields(current.getFieldType(), segments[i]);
            }

            if (next == null) {
                return null;
            }
            path.append('.').append(next.getName());
            current = next;
        }

        return new MatchResult(current, path.toString());
    }

    /** Find a variable in the given list by normalized-equality or contains match. */
    private static AIContextVariable findByNormalizedName(String name, List<AIContextVariable> vars) {

        String normalized = normalize(name);

        // Exact normalized match first
        for (AIContextVariable var : vars) {
            if (normalized.equals(normalize(var.getName()))) {
                return var;
            }
        }
        // Contains fallback
        for (AIContextVariable var : vars) {
            String normalizedVar = normalize(var.getName());
            if (normalizedVar.contains(normalized) || normalized.contains(normalizedVar)) {
                return var;
            }
        }
        return null;
    }

    /**
     * Looks up a subfield by name in the fixed-subfield map for predefined complex types
     * (Address, Location, DateRange, DateTimeRange, Phone). Returns a synthetic
     * AIContextVariable with the known fieldType when found, or null otherwise.
     */
    private static AIContextVariable findInFixedSubfields(String parentType, String subfieldName) {

        if (parentType == null || subfieldName == null) {
            return null;
        }

        // Case-insensitive lookup for parent type
        Map<String, String> subs = null;
        for (Map.Entry<String, Map<String, String>> entry : FIXED_SUBFIELDS.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(parentType)) {
                subs = entry.getValue();
                break;
            }
        }
        if (subs == null) {
            return null;
        }

        String normalized = normalize(subfieldName);

        // Exact normalized match
        for (Map.Entry<String, String> sub : subs.entrySet()) {
            if (normalize(sub.getKey()).equals(normalized)) {
                return new AIContextVariable(sub.getKey(), sub.getValue());
            }
        }
        // Contains fallback
        for (Map.Entry<String, String> sub : subs.entrySet()) {
            String normalizedSub = normalize(sub.getKey());
            if (normalizedSub.contains(normalized) || normalized.contains(normalizedSub)) {
                return new AIContextVariable(sub.getKey(), sub.getValue());
            }
        }
        return null;
    }

    /** Fuzzy search across all levels when the name has no dot path. */
    private static MatchResult fuzzySearchAllLevels(String name, List<AIContextVariable> contextVariables) {

        String normalized = normalize(name);

        // Pass 1: top-level exact (normalised)
        for (AIContextVariable var : contextVariables) {
            if (normalized.equals(normalize(var.getName()))) {
                return new MatchResult(var, var.getName());
            }
        }

        // Pass 2: top-level contains
        for (AIContextVariable var : contextVariables) {
            String normalizedVar = normalize(var.getName());
            if (normalizedVar.contains(normalized) || normalized.contains(normalizedVar)) {
                return new MatchResult(var, var.getName());
            }
        }

        // Pass 3: recursive subfield exact
        for (AIContextVariable var : contextVariables) {
            MatchResult found = searchSubfields(var, normalized, var.getName(), true);
            if (found != null) {
                return found;
            }
        }

        // Pass 4: recursive subfield contains
        for (AIContextVariable var : contextVariables) {
            MatchResult found = searchSubfields(var, normalized, var.getName(), false);
            if (found != null) {
                return found;
            }
        }

        return null;
    }

    private static MatchResult searchSubfields(AIContextVariable parent,
                                               String normalizedSearch,
                                               String parentPath,
                                               boolean exactOnly) {

        List<AIContextVariable> subs = parent.getSubAIContextVariables();
        if (subs == null || subs.isEmpty()) {
            return null;
        }

        for (AIContextVariable sub : subs) {
            String subPath = parentPath + "." + sub.getName();
            String normalizedSub = normalize(sub.getName());

            boolean matched = exactOnly
                    ? normalizedSearch.equals(normalizedSub)
                    : (normalizedSub.contains(normalizedSearch) || normalizedSearch.contains(normalizedSub));

            if (matched) {
                return new MatchResult(sub, subPath);
            }

            MatchResult deeper = searchSubfields(sub, normalizedSearch, subPath, exactOnly);
            if (deeper != null) {
                return deeper;
            }
        }

        return null;
    }

    private static String normalize(String name) {

        if (name == null) {
            return "";
        }
        return name.toLowerCase().replaceAll("[\\s_\\-]+", "");
    }

    // -------------------------------------------------------------------------
    // Type compatibility
    // -------------------------------------------------------------------------

    /**
     * Returns {@code true} when a variable of {@code sourceType} can be assigned
     * as default for a field of {@code targetType}.
     *
     * <p>Compatibility groups:
     * <ul>
     *   <li>Text-like: all mutually compatible</li>
     *   <li>Numeric (Number/Calculation/Currency/Percentage/Unit): all mutually compatible.
     *       <b>Rating is NOT in this group</b> — it is constrained to 1-5 and only
     *       compatible with itself.</li>
     *   <li>PickList ↔ Checkboxes: cross-compatible (both multi-select).
     *       <b>PickOne is NOT in this group</b> — it is single-select and only
     *       compatible with itself.</li>
     *   <li>All other types (Rating, PickOne, Switch, Date, Time, Entity, MultiField,
     *       List, Address, Location, Phone, etc.): exact match only (case-insensitive)</li>
     * </ul>
     */
    public static boolean isTypeCompatible(String sourceType, String targetType) {

        if (sourceType == null || targetType == null) {
            return true;
        }

        String src = sourceType.trim();
        String tgt = targetType.trim();

        if (src.equalsIgnoreCase(tgt)) {
            return true;
        }

        if (containsIgnoreCase(TEXT_LIKE, src) && containsIgnoreCase(TEXT_LIKE, tgt)) {
            return true;
        }

        if (containsIgnoreCase(NUMERIC, src) && containsIgnoreCase(NUMERIC, tgt)) {
            return true;
        }

        if (containsIgnoreCase(PICKLIST_GROUP, src) && containsIgnoreCase(PICKLIST_GROUP, tgt)) {
            return true;
        }

        return false;
    }

    /** Case-insensitive set membership check. */
    private static boolean containsIgnoreCase(Set<String> set, String value) {
        for (String s : set) {
            if (s.equalsIgnoreCase(value)) {
                return true;
            }
        }
        return false;
    }
}
