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

package app.krista.extensions.ai.studio_ai.prompts;

import app.krista.extensions.ai.studio_ai.constants.ResourceLoader;
import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;
import app.krista.extensions.ai.studio_ai.step_json_builder.AttributeRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.DEFAULT_ZONE;
import static app.krista.extensions.ai.studio_ai.constants.PromptConstants.*;
import static app.krista.extensions.ai.studio_ai.step_json_builder.AttributeRegistry.resolveAttributeDocumentation;
import static app.krista.extensions.ai.studio_ai.utils.ExtensionUtils.buildDateContext;

public class ManageInfoPrompt {

    private static final Logger LOGGER = LoggerFactory.getLogger(ManageInfoPrompt.class);

    private final String base;
    private final String examples;
    private static final String FIELD_ATTRIBUTE_SCHEMA = "<<FIELD_ATTRIBUTE_SCHEMA>>";

    private static ManageInfoPrompt INSTANCE;

    private ManageInfoPrompt(String base, String examples) {
        this.base = base;
        this.examples = examples;
    }

    /**
     * Get the complete manage info prompt with context variables and query.
     * Thread-safe singleton initialization using double-checked locking.
     *
     * <p>Entity-awareness:
     * If optionsSettings contains a Boolean "hasEntityReference" flag, it is used to inform the
     * Field Operations LLM whether the current query explicitly mentions an entity/entities.
     *
     * Behaviour:
     * - When false (or absent): Entity fieldType is treated as out of scope and must NOT be used.
     * - When true: The LLM MUST use fieldType "Entity" for the main entity object mentioned in the query
     *   (e.g., "create student entity"), and MUST NOT model that object as a MultiField.
     *   MultiField should only be used for non-entity groupings.
     *
     * Additionally, when optionsSettings contains an "entityMetadataSummary" String, it is appended
     * to the prompt so the LLM knows which fields exist on the identified entity/entities and can
     * ignore unknown fields from the query.
     *
     * @param contextVariables List of available context variables
     * @param optionsSettings Optional settings (may contain "hasEntityReference", "entityMetadataSummary")
     * @param query User query
     * @return Complete prompt string
     */
    public static String get(List<AIContextVariable> contextVariables, Map<String, Object> optionsSettings, String query) {
        // Get dynamic attribute documentation from registry (filtered by field types if Phase 1 provided them)
        String attributeDocs = resolveAttributeDocumentation(optionsSettings);

        if (INSTANCE == null) {
            synchronized (ManageInfoPrompt.class) {
                if (INSTANCE == null) {
                    String base = ResourceLoader.getResourceFileAsString("prompts/manage_info.txt");
                    String examples = ResourceLoader.getResourceFileAsString("examples/manage_info.txt");
                    INSTANCE = new ManageInfoPrompt(base, examples);
                }
            }
        }

        // Add date context for accurate timestamp calculation using user's timezone
        String zone = optionsSettings != null ? (String) optionsSettings.get("KristaTimeZone") : null;
        ZoneId zoneId = zone == null ? DEFAULT_ZONE : ZoneId.of(zone);
        String dateContext = buildDateContext(zoneId);

        String prompt = INSTANCE.base
                .replace(DATE, dateContext)
                .replace(CONTEXT_VARIABLES, contextVariables.toString())
                .replace(FIELD_ATTRIBUTE_SCHEMA, attributeDocs)
                .replace(QUERY, query);

        // Determine entity context from optionsSettings (if provided)
        boolean hasEntityReference = false;
        String entityMetadataSummary = null;
        if (optionsSettings != null) {
            Object flag = optionsSettings.get("hasEntityReference");
            if (flag instanceof Boolean) {
                hasEntityReference = (Boolean) flag;
            } else if (flag instanceof String) {
                hasEntityReference = Boolean.parseBoolean((String) flag);
            }

            Object summary = optionsSettings.get("entityMetadataSummary");
            if (summary instanceof String && !((String) summary).isEmpty()) {
                entityMetadataSummary = (String) summary;
            }
        }

        // Explicitly tell the LLM whether Entity fieldType is in scope for this query.
        if (hasEntityReference) {
            prompt += "\n\nENTITY CONTEXT:\n" +
                    "- The query explicitly mentions an entity or entities.\n" +
                    "- For the main object described as an entity, you MUST use fieldType \"Entity\".\n" +
                    "- DO NOT represent this main entity as MultiField or any other fieldType. MultiField is only for non-entity groupings.\n";

            if (entityMetadataSummary != null) {
                prompt += "\nIDENTIFIED ENTITY METADATA:\n" + entityMetadataSummary + "\n";
                prompt += "\nCRITICAL - ENTITY NAME VALIDATION AND MATCHING:\n" +
                        "- You MUST ONLY use entity names that are listed in the IDENTIFIED ENTITY METADATA section above.\n" +
                        "- FLEXIBLE MATCHING: When matching entity names from the query to the IDENTIFIED ENTITY METADATA list, you should:\n" +
                        "  * Allow minor spelling mistakes/typos (e.g., \"Studnet\" → \"Student\", \"Cusotmer\" → \"Customer\", \"Employe\" → \"Employee\")\n" +
                        "  * Allow short forms/abbreviations (e.g., \"Cust\" → \"Customer\", \"Emp\" → \"Employee\", \"Proj\" → \"Project\")\n" +
                        "  * Match case-insensitively (e.g., \"student\" → \"Student\", \"CUSTOMER\" → \"Customer\", \"employee\" → \"Employee\")\n" +
                        "  * Allow partial matches if unambiguous (e.g., if only \"Customer\" exists, \"Cust\" matches \"Customer\")\n" +
                        "- EXACT OUTPUT: The OUTPUT entityName must use the EXACT name from the IDENTIFIED ENTITY METADATA list (preserve exact spelling and case)\n" +
                        "- If the query mentions an entity name that CANNOT be reasonably matched to any entity in the list, DO NOT create an Entity infoItem.\n" +
                        "- Instead, treat it as a MultiField or ignore it if it doesn't match any available entity.\n" +
                        "- NEVER invent or create new entity names that are not in the IDENTIFIED ENTITY METADATA.\n\n" +
                        "- Example: If the list shows \"Student\", \"Teacher\", \"Course\" and the query mentions \"Professor\", DO NOT use entityName \"Professor\".\n" +
                        "- Example: If the list shows \"Ticket Project\", \"Task\" and the query mentions \"Project Manager\", DO NOT use entityName \"Project Manager\".\n";
            }
        } else {
            prompt += "\n\nENTITY CONTEXT:\n" +
                    "- The query does NOT explicitly mention the words \"entity\" or \"entities\".\n" +
                    "- For this query, treat Entity fieldType as OUT OF SCOPE.\n" +
                    "- DO NOT use fieldType \"Entity\" in any infoItem; instead use MultiField or other supported fieldTypes.\n";
        }

        return prompt + INSTANCE.examples;
    }
}
