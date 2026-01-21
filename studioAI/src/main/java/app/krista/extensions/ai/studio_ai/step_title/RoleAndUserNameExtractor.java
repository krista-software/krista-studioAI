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

package app.krista.extensions.ai.studio_ai.step_title;

import app.krista.extensions.ai.studio_ai.constants.Constants;
import app.krista.extensions.ai.studio_ai.dto.ConversationStep;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;

@SuppressWarnings("unchecked")
public class RoleAndUserNameExtractor {

    private static final Logger LOGGER = LoggerFactory.getLogger(RoleAndUserNameExtractor.class);
    private final Map<String, Object> options;
    private final ConversationStep step;

    public RoleAndUserNameExtractor(ConversationStep step, Map<String, Object> options) {
        this.options = options;
        this.step = step;
    }

    @SuppressWarnings({"removal"})
    public String getRoleOrUser() {
        Map<String, Object> attributes = step.getAttributes();

        if (attributes.containsKey(Constants.TARGET_AUDIENCE)) {
            Map<String, Object> targetAudience = getFirstTargetAudience(attributes);
            String role = extractRole(targetAudience);
            if (!role.isEmpty()) {
                return role;
            }

            String person = extractPerson(targetAudience);
            if (!person.isEmpty()) {
                return person;
            }

            if (isEveryone(targetAudience)) {
                return "everyone";
            }
        }
        return "";
    }

    /**
     * Retrieves the first target audience from the attributes.
     *
     * @param attributes The attributes map containing target audiences.
     * @return The first target audience as a map.
     */
    private Map<String, Object> getFirstTargetAudience(Map<String, Object> attributes) {
        List<Map<String, Object>> targetAudiences = (List<Map<String, Object>>) attributes.get(Constants.TARGET_AUDIENCE);
        if (targetAudiences == null || targetAudiences.isEmpty()) {
            LOGGER.error("Target audiences are missing or empty");
            return Map.of(); // Return an empty map or handle as needed
        }
        return targetAudiences.getFirst();
    }

    /**
     * Extracts the role from the target audience.
     *
     * @param targetAudience The target audience map.
     * @return The role as a string. Returns "Multiple Role's user" if multiple roles are found.
     */
    private String extractRole(Map<String, Object> targetAudience) {
        List<String> roleIDs = (List<String>) targetAudience.getOrDefault(Constants.ROLES, List.of());

        if (roleIDs.size() == 1) {
            String roleID = roleIDs.getFirst();
            Map<String, String> roles = (Map<String, String>) options.get(Constants.ROLES);
            return roles.entrySet().stream()
                    .filter(entry -> entry.getValue().equals(roleID))
                    .map(Map.Entry::getKey)
                    .findFirst()
                    .orElse("");
        } else if (roleIDs.size() > 1) {
            return "multiple roles user";
        }
        return "";
    }

    /**
     * Extracts the person from the target audience.
     *
     * @param targetAudience The target audience map.
     * @return The person as a string. Returns "Multiple users" if multiple people are found.
     */
    private String extractPerson(Map<String, Object> targetAudience) {
        List<String> peopleIDs = (List<String>) targetAudience.getOrDefault(Constants.PEOPLE, List.of());

        if (peopleIDs.size() == 1) {
            String personID = peopleIDs.getFirst();
            Map<String, String> people = (Map<String, String>) options.get(Constants.PEOPLE);
            return people.entrySet().stream()
                    .filter(entry -> entry.getValue().equals(personID))
                    .map(Map.Entry::getKey)
                    .findFirst()
                    .orElse("");
        } else if (peopleIDs.size() > 1) {
            return "multiple users";
        }
        return "";
    }

    /**
     * Checks if the target audience includes everyone.
     *
     * @param targetAudience The target audience map.
     * @return True if the target audience includes everyone, false otherwise.
     */
    private boolean isEveryone(Map<String, Object> targetAudience) {
        Map<String, Object> peopleVars = (Map<String, Object>) targetAudience.get("peopleVars");
        Map<String, Object> roleVars = (Map<String, Object>) targetAudience.get("roleVars");

        return peopleVars.isEmpty() && roleVars.isEmpty() &&
                ((List<String>) targetAudience.getOrDefault(Constants.ROLES, List.of())).isEmpty() &&
                ((List<String>) targetAudience.getOrDefault(Constants.PEOPLE, List.of())).isEmpty();
    }


}
