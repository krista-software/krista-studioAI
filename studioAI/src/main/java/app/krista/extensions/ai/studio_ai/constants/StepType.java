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

public enum StepType {
    SYSTEM_TRIGGER("CST_1020"),
    PERSON_MAKES_A_REQUEST("CST_1010"),
    INFORM_A_PERSON("CST_1030"),
    ASK_A_PERSON("CST_1040"),
    ASK_A_SYSTEM("CST_1050"),
    MAKE_A_DECISION("CST_1070"),
    LOOP("CST_1100"),
    RESPONSE_RECEIVED("CST_1060"),
    CALL_ANOTHER_CONVERSATION("CST_1075"),
    END_CONVERSATION("CST_1080"),
    ASK_KRISTA_AI("CST_1120"),
    MANAGE_INFORMATION("CST_1130");

    private final String name;

    StepType(String name) {
        this.name = name;
    }

    public boolean equalsName(String otherName) {
        return name.equals(otherName);
    }

    public String toString() {
        return this.name;
    }

    public static StepType fromString(String name) {
        for (StepType type : StepType.values()) {
            if (type.name.equals(name)) {
                return type;
            }
        }
        return null;
    }
}
