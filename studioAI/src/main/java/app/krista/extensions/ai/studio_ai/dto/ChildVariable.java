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

package app.krista.extensions.ai.studio_ai.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * Represents a single variable from a child conversation, including nested sub-fields
 * for complex types like List, MultiField, and EntityReference.
 *
 * <p>Used by {@code ChildConversationVariableExtractor} to represent the input/output
 * variables of a child conversation that can be called via Call Another Conversation (CST_1075).</p>
 *
 * <p>Nesting is represented recursively: a MultiField variable contains sub-fields as
 * {@code ChildVariable} entries, a List contains its inner type as a single sub-field, etc.
 * Maximum nesting depth is enforced at extraction time (20 levels).</p>
 *
 * <p>For PickOne/PickList fields, {@code options} stores the available choices.
 * For EntityReference fields, {@code entityId} stores the entity ID for metadata lookup.</p>
 */
public class ChildVariable {

    private final String name;
    private final String fieldType;
    private final List<ChildVariable> subFields;
    private final List<String> options;
    private final String entityId;

    /**
     * Creates a leaf variable with no sub-fields, no options.
     *
     * @param name      the variable name (e.g. "Name", "Age")
     * @param fieldType the simple field type (e.g. "Text", "Number")
     */
    public ChildVariable(String name, String fieldType) {

        this(name, fieldType, new ArrayList<>(), new ArrayList<>(), null);
    }

    /**
     * Creates a variable with nested sub-fields for complex types.
     *
     * @param name      the variable name (e.g. "contact details", "addresses")
     * @param fieldType the simple field type (e.g. "MultiField", "List")
     * @param subFields the nested sub-fields; must not be null
     */
    public ChildVariable(String name, String fieldType, List<ChildVariable> subFields) {

        this(name, fieldType, subFields, new ArrayList<>(), null);
    }

    /**
     * Creates a variable with sub-fields and options.
     *
     * @param name      the variable name
     * @param fieldType the simple field type
     * @param subFields the nested sub-fields
     * @param options   the available choices for PickOne/PickList fields
     */
    public ChildVariable(String name, String fieldType, List<ChildVariable> subFields, List<String> options) {

        this(name, fieldType, subFields, options, null);
    }

    /**
     * Full constructor with all fields.
     *
     * @param name      the variable name
     * @param fieldType the simple field type
     * @param subFields the nested sub-fields
     * @param options   the available choices for PickOne/PickList fields
     * @param entityId  the entity ID for EntityReference fields (for metadata lookup)
     */
    public ChildVariable(String name, String fieldType, List<ChildVariable> subFields,
                          List<String> options, String entityId) {

        this.name = name;
        this.fieldType = fieldType;
        this.subFields = subFields != null ? subFields : new ArrayList<>();
        this.options = options != null ? options : new ArrayList<>();
        this.entityId = entityId;
    }

    /**
     * Returns the variable name.
     *
     * @return variable name, never null
     */
    public String getName() {

        return name;
    }

    /**
     * Returns the simple field type name (e.g. "Text", "MultiField", "List").
     *
     * @return field type, never null
     */
    public String getFieldType() {

        return fieldType;
    }

    /**
     * Returns the nested sub-fields for complex types.
     * Empty list for leaf/simple types.
     *
     * @return sub-fields list, never null
     */
    public List<ChildVariable> getSubFields() {

        return subFields;
    }

    /**
     * Returns {@code true} if this variable has nested sub-fields.
     *
     * @return true if sub-fields are present
     */
    public boolean hasSubFields() {

        return !subFields.isEmpty();
    }

    /**
     * Returns the available choices for PickOne/PickList fields.
     * Empty list for non-option types.
     *
     * @return options list, never null
     */
    public List<String> getOptions() {

        return options;
    }

    /**
     * Returns {@code true} if this variable has available choices (PickOne/PickList).
     *
     * @return true if options are present
     */
    public boolean hasOptions() {

        return !options.isEmpty();
    }

    /**
     * Returns the entity ID for EntityReference fields, or null for other types.
     * Can be used to look up entity field definitions from metadata.
     *
     * @return entity ID, or null
     */
    public String getEntityId() {

        return entityId;
    }
}
