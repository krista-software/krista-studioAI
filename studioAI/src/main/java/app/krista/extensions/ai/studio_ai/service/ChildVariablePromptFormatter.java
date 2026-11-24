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

import app.krista.extensions.ai.studio_ai.dto.ChildConversationVariables;
import app.krista.extensions.ai.studio_ai.dto.ChildVariable;

import java.util.List;

/**
 * Formats {@link ChildConversationVariables} into a compact text representation
 * for the LLM to use during analysis.
 *
 * <p>Recursively formats nested structures up to {@value #MAX_FORMAT_DEPTH} levels deep
 * to prevent unbounded token expansion while preserving full structural visibility.</p>
 *
 * <p>Top-level format examples:</p>
 * <ul>
 *   <li>Simple: {@code Name (Text)}</li>
 *   <li>Options: {@code Status (PickOne: Active, Inactive, OnHold)}</li>
 *   <li>List: {@code FavCities (List of Text)}</li>
 *   <li>MultiField: {@code contact (MultiField: PhoneNumber/Phone, City/City)}</li>
 *   <li>Entity: {@code Student (EntityRef(Student))}</li>
 *   <li>DateRange: {@code period (DateRange: from, to)}</li>
 *   <li>Deep nesting: {@code depts (List of MultiField: name/Text, members/List of EntityRef(Employee))}</li>
 * </ul>
 *
 * <p>Inline sub-field format (slash notation with recursive nesting):</p>
 * <ul>
 *   <li>Simple: {@code name/Text}</li>
 *   <li>Options: {@code status/PickOne[Active, Inactive]}</li>
 *   <li>List of simple: {@code tags/List of Text}</li>
 *   <li>List of complex: {@code members/List of MultiField(name/Text, age/Number)}</li>
 *   <li>MultiField nested: {@code details/MultiField(street/Text, city/City)}</li>
 *   <li>DateRange: {@code period/DateRange(from, to)}</li>
 * </ul>
 */
public final class ChildVariablePromptFormatter {

    /** Maximum formatting depth to prevent unbounded token expansion. */
    private static final int MAX_FORMAT_DEPTH = 5;

    /** Maximum PickOne/PickList options to display before truncating. */
    private static final int MAX_OPTIONS_DISPLAY = 10;

    private ChildVariablePromptFormatter() {

        // Utility class — no instances.
    }

    /**
     * Formats the extracted child conversation variables into compact LLM-readable text.
     *
     * @param variables the extracted variables
     * @return formatted text, never null
     */
    public static String format(ChildConversationVariables variables) {

        if (variables == null) {

            return "No variable data available.";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Child conversation '").append(variables.getConversationName()).append("' variables:\n");
        sb.append("Inputs: ").append(formatVariableList(variables.getInputs())).append("\n");
        sb.append("Outputs: ").append(formatVariableList(variables.getOutputs()));

        return sb.toString();
    }

    /**
     * Formats a list of variables into a comma-separated compact string.
     * Returns "none" if the list is empty.
     */
    private static String formatVariableList(List<ChildVariable> variables) {

        if (variables == null || variables.isEmpty()) {

            return "none";
        }

        StringBuilder sb = new StringBuilder();
        for (int index = 0; index < variables.size(); index++) {

            if (index > 0) {

                sb.append(", ");
            }

            sb.append(formatTopLevel(variables.get(index)));
        }

        return sb.toString();
    }

    // ─────────────────────────────────────────────────────────────────────
    // TOP-LEVEL FORMAT: "name (Type)" or "name (Type: details)"
    // Used for the comma-separated variable list.
    // ─────────────────────────────────────────────────────────────────────

    /**
     * Formats a single top-level variable: {@code name (Type: details)}.
     * Dispatches to type-specific formatters with depth=0.
     */
    private static String formatTopLevel(ChildVariable variable) {

        String name = variable.getName();
        String type = variable.getFieldType();

        // Leaf with no sub-fields
        if (!variable.hasSubFields()) {

            if (variable.hasOptions()) {

                return name + " (" + type + ": " + formatOptions(variable.getOptions()) + ")";
            }

            return name + " (" + type + ")";
        }

        if ("List".equalsIgnoreCase(type)) {

            return name + " (List of " + formatInnerType(variable.getSubFields(), 1) + ")";
        }

        if ("MultiField".equalsIgnoreCase(type)) {

            return name + " (MultiField: " + formatSubFieldList(variable.getSubFields(), 1) + ")";
        }

        if ("DateRange".equalsIgnoreCase(type) || "DateTimeRange".equalsIgnoreCase(type)) {

            return name + " (" + type + ": from, to)";
        }

        return name + " (" + type + ")";
    }

    // ─────────────────────────────────────────────────────────────────────
    // INLINE SUB-FIELD FORMAT: "name/Type" or "name/Type(details)"
    // Used inside MultiField and List sub-field lists. Recursive with depth.
    // ─────────────────────────────────────────────────────────────────────

    /**
     * Formats a list of sub-fields in inline slash notation, separated by commas.
     * Each sub-field is formatted by {@link #formatSubFieldSingle}.
     *
     * @param subFields the sub-fields to format
     * @param depth     current formatting depth (incremented per nesting level)
     * @return comma-separated inline string
     */
    private static String formatSubFieldList(List<ChildVariable> subFields, int depth) {

        StringBuilder sb = new StringBuilder();
        for (int index = 0; index < subFields.size(); index++) {

            if (index > 0) {

                sb.append(", ");
            }

            sb.append(formatSubFieldSingle(subFields.get(index), depth));
        }

        return sb.toString();
    }

    /**
     * Formats a single sub-field in inline slash notation with recursive nesting.
     *
     * <p>Format by type:</p>
     * <ul>
     *   <li>Simple leaf: {@code name/Type}</li>
     *   <li>With options: {@code name/PickOne[Active, Inactive]}</li>
     *   <li>List: {@code name/List of <innerType>}</li>
     *   <li>MultiField: {@code name/MultiField(sub1/Type1, sub2/Type2)}</li>
     *   <li>DateRange: {@code name/DateRange(from, to)}</li>
     *   <li>At MAX_FORMAT_DEPTH: {@code name/Type} (no recursion)</li>
     * </ul>
     *
     * @param sub   the sub-field variable
     * @param depth current formatting depth
     * @return inline formatted string
     */
    private static String formatSubFieldSingle(ChildVariable sub, int depth) {

        String name = sub.getName();
        String type = sub.getFieldType();

        // At max depth — stop recursing, just show name/type
        if (depth >= MAX_FORMAT_DEPTH) {

            return name + "/" + type;
        }

        // Leaf with no sub-fields
        if (!sub.hasSubFields()) {

            if (sub.hasOptions()) {

                return name + "/" + type + "[" + formatOptions(sub.getOptions()) + "]";
            }

            return name + "/" + type;
        }

        // List — show inner type with recursion
        if ("List".equalsIgnoreCase(type)) {

            return name + "/List of " + formatInnerType(sub.getSubFields(), depth + 1);
        }

        // MultiField — show sub-fields in parentheses
        if ("MultiField".equalsIgnoreCase(type)) {

            return name + "/MultiField(" + formatSubFieldList(sub.getSubFields(), depth + 1) + ")";
        }

        // DateRange/DateTimeRange — show from/to
        if ("DateRange".equalsIgnoreCase(type) || "DateTimeRange".equalsIgnoreCase(type)) {

            return name + "/" + type + "(from, to)";
        }

        return name + "/" + type;
    }

    // ─────────────────────────────────────────────────────────────────────
    // INNER TYPE FORMAT: Used by List to describe what's inside.
    // Returns just the type description (no name prefix).
    // ─────────────────────────────────────────────────────────────────────

    /**
     * Formats the inner type of a List field. Called by both top-level and inline List formatters.
     *
     * <p>The subFields list should contain exactly one entry (the inner type "item").
     * Returns just the type description without a name prefix.</p>
     *
     * <p>Examples:</p>
     * <ul>
     *   <li>Simple inner: {@code "Text"}</li>
     *   <li>Inner with options: {@code "PickOne[Active, Inactive]"}</li>
     *   <li>Complex inner: {@code "MultiField(name/Text, age/Number)"}</li>
     *   <li>At MAX_FORMAT_DEPTH: {@code "MultiField"} (no details)</li>
     * </ul>
     *
     * @param subFields the List's sub-fields (single "item" entry)
     * @param depth     current formatting depth
     * @return formatted inner type string
     */
    private static String formatInnerType(List<ChildVariable> subFields, int depth) {

        if (subFields == null || subFields.isEmpty()) {

            return "?";
        }

        ChildVariable innerType = subFields.get(0);
        String type = innerType.getFieldType();

        // At max depth — just show type name
        if (depth >= MAX_FORMAT_DEPTH) {

            return type;
        }

        // Leaf with no sub-fields
        if (!innerType.hasSubFields()) {

            if (innerType.hasOptions()) {

                return type + "[" + formatOptions(innerType.getOptions()) + "]";
            }

            return type;
        }

        // Inner type is MultiField — show its sub-fields
        if ("MultiField".equalsIgnoreCase(type)) {

            return "MultiField(" + formatSubFieldList(innerType.getSubFields(), depth + 1) + ")";
        }

        // Inner type is List — nested list (List of List of ...)
        if ("List".equalsIgnoreCase(type)) {

            return "List of " + formatInnerType(innerType.getSubFields(), depth + 1);
        }

        // Inner type is DateRange/DateTimeRange
        if ("DateRange".equalsIgnoreCase(type) || "DateTimeRange".equalsIgnoreCase(type)) {

            return type + "(from, to)";
        }

        return type;
    }

    // ─────────────────────────────────────────────────────────────────────
    // OPTIONS FORMAT: For PickOne/PickList available choices.
    // ─────────────────────────────────────────────────────────────────────

    /**
     * Formats PickOne/PickList options as a compact inline string.
     * Caps at {@value #MAX_OPTIONS_DISPLAY} options to avoid token bloat.
     *
     * @param options the available choices
     * @return inline string like "Active, Inactive, OnHold" or "Opt1, Opt2, ... and 5 more"
     */
    private static String formatOptions(List<String> options) {

        if (options.size() <= MAX_OPTIONS_DISPLAY) {

            return String.join(", ", options);
        }

        List<String> displayed = options.subList(0, MAX_OPTIONS_DISPLAY);
        int remaining = options.size() - MAX_OPTIONS_DISPLAY;
        return String.join(", ", displayed) + ", ... and " + remaining + " more";
    }
}
