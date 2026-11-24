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

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.gson.Gson;

import java.time.ZoneId;
import java.time.ZoneOffset;

public class Constants {

    public static final String CLAUDE = "Claude";
    public static final String OPENAI = "OpenAI";

    // Extension field names
    public static final String PRIMARY_LLM = "Primary LLM";
    public static final String PRIMARY_LLM_API_KEY = "Primary LLM API Key";
    public static final String FALLBACK_LLM = "Fallback LLM";
    public static final String FALLBACK_LLM_API_KEY = "Fallback LLM API Key";
    public static final String CONDITION = "condition";
    public static final String CHILDREN = "children";
    public static final Gson GSON = new Gson();
    public static final ZoneId DEFAULT_ZONE = ZoneOffset.UTC;
    public static final String CONDITION_TYPE = "conditionType";
    public static final String DECISION_TABLE = "decisionTable";
    public static final String SWITCH_CASE = "switchCase";
    public static final String DATA_PRESENT = "dataPresent";
    public static final String IF_ELSE = "ifElse";
    public static final String EXPRESSION = "expression";
    public static final String BRANCH = "branch";
    public static final String LOOPING_TYPE = "loopingType";
    public static final String COLLECTION = "collection";
    public static final String STEP_NAME = "stepName";
    public static final String STEP_DESCRIPTION = "stepDescription";
    public static final String ROLES = "roles";
    public static final String PEOPLE = "people";
    public static final String PROMPT =
            "Generate a more informative title for the step in less than ten words. The output should only contain the text for the title without any quotations or special characters";
    public static final String PROMPT_FOR_CONDITION =
            "\nGenerate title in less than 8 words from given expression, response should contain only title without any special characters";
    public static final String PROMPT_FOR_DESCRIPTION =
            "Generate a comprehensive, detailed description that explains what this step does. " +
            "Write in complete, flowing sentences that read like a proper description - NOT like bullet points or a list. " +
            "Use connecting words to create narrative flow: 'This step...', 'It then...', 'After that...', 'Next...', 'Finally...'. " +
            "CRITICAL: ONLY describe what is ACTUALLY present in the step data. " +
            "NEVER mention what is NOT present (don't say 'No fields', 'No systems', 'No messages', 'No notifications', etc.). " +
            "If something doesn't exist in the data, simply don't mention it at all. " +
            "Be thorough and comprehensive - include every important detail about what the step does. " +
            "Avoid filler phrases like 'Here's how it works', 'To summarize', 'from start to finish'. " +
            "Every sentence must describe an actual action, data, or behavior from the step data. " +
            "Use natural, conversational language that is easy to understand. " +
            "The output should be descriptive text without quotations or special characters at the beginning or end";
    public static final String MESSAGE = "message";
    public static final String MESSAGE_TEMPLATE = "messageTemplate";
    public static final String FIELD_NAME = "fieldName";
    public static final String FIELD_TYPE1 = "fieldType";
    public static final String PAGES = "pages";
    public static final String FIELD = "field";
    public static final String OPERATION_TYPE = "operationType";
    public static final String SCHEDULE_TYPE = "scheduleType";
    public static final String TARGET_AUDIENCE = "targetAudience";
    public static final String ERROR_MESSAGE = "errorMessage";
    public static final String EXTENSION_INVOKER = "extensionInvoker";
    public static final String ENTITY_REQUEST = "entityRequest";
    public static final String REQUEST = "request";
    public static final String ENTITY_NAME = "entityName";
    public static final String CONVERSATIONS = "conversations";
    public static final String TYPE = "type";
    public static final String VALUE_TYPE = "valueType";
    public static final String VALUE = "value";
    public static final String SCOPE = "scope";
    public static final String PART = "part";
    public static final String NAME = "name";
    public static final String TO = "to";
    public static final String FROM = "from";
    public static final String ARG_LABEL = "argLabel";
    public static final String TITLE = "title";
    public static final String DESCRIPTION = "description";
    public static final String ICON = "icon";
    public static final String CONVERSATION_NAME = "conversationName";
    public static final String CHANNEL_NAME = "channelName";
    public static final String GENERIC_ENTITIES_MAPPING = "genericEntitiesMapping";
    public static final String RESPONSE_OUTPUT_MAPPING = "responseOutputMapping";
    public static final String RESPONSE_OUTPUT = "responseOutput";
    public static final String DATA_PRESENT_CONDITIONS = "dataPresentConditions";
    public static final String FUNCTION_NAME = "functionName";
    public static final String INFO_ITEMS = "infoItems";
    public static final String INFO_TYPE = "infoType";
    public static final String VARIABLE = "variable";
    public static final String FRAME = "frame";
    public static final String PARENT_MAP = "parentMap";
    public static final String ALLOW_SYSTEM_DELETE = "allowSystemDelete";
    public static final String FIELDS = "fields";
    public static final String MULTI_FIELD = "multifield";
    public static final String LIST = "list";
    public static final String TABLE = "table";
    public static final String FILE = "file";
    public static final String CAMERA = "camera";
    // ManageInfo constants
    public static final String LLM_RESPONSE_KEY = "LLM Response";
    public static final String AI_ASSIST = "AI_Assist";
    public static final String FIELD_CONTEXT = "FIELD_CONTEXT";
    public static final String PREDICTION_FIELD_LIST = "predictionFieldList";
    public static final String PROBLEM_STATEMENT = "problemStatement";
    public static final String INPUT_VARIABLE_NAME_TEMPLATES = "inputVariableNameTemplates";
    public static final String INPUT_VARIABLES_TYPE_MAP = "inputVariablesTypeMap";
    public static final String AI_ASSIST_FIELD = "aiAssist";
    public static final String OPERATIONS = "operations";
    public static final String INSTRUCTION = "instruction";
    public static final String SUB_FIELDS = "subFields";
    public static final String ATTRIBUTES = "attributes";
    public static final String INNER_FIELD_TYPE = "innerFieldType";
    public static final String LIST_ITEM_TYPE = "listItemType";
    public static final String ACTIONS = "actions";
    public static final String INPUT_VARIABLES = "inputVariables";
    public static final String OPERATION_TYPE_CREATE = "Create";
    public static final String OPERATION_TYPE_UPDATE = "Update";
    public static final String VARIABLE_NAME = "variableName";
    public static final String FIELD_TYPE = "fieldType";
    public static final String FORMULA = "formula";
    public static final String VISUAL_WIDTH = "visualWidth";
    public static final String TRIM = "trim";
    public static final String REQUIRED = "required";
    public static final String OPTIONS = "options";
    public static final String NLP_HINTS = "nlpHints";
    public static final String HIGH_THRESHOLD = "highThreshold";
    public static final String LOW_THRESHOLD = "lowThreshold";
    public static final String MESSAGE_TEMPLATE_PREFIX = "<messageTemplate>";
    public static final String MESSAGE_TEMPLATE_SUFFIX = "</messageTemplate>";
    public static final String CURRENT = "current";

    // Entity-related constants
    public static final String WORKSPACE_ENTITIES_METADATA = "workspaceEntitiesMetaData";
    public static final String ENTITY_METADATA_SUMMARY = "entityMetadataSummary";
    public static final String IDENTIFIED_ENTITIES = "identifiedEntities";
    public static final String ENTITY_ID = "entityId";
    public static final String CATALOG_TYPE = "catalogType";
    public static final String CATALOG_ID = "catalogId";
    public static final String ECOSYSTEM_NAME = "ecosystemName";
    public static final String ECOSYSTEM_ID = "ecosystemId";
    public static final String DOMAIN_NAME = "domainName";
    public static final String DOMAIN_ID = "domainId";
    public static final String INVOKER_ID = "invokerId";
    public static final String INVOKERS = "invokers";
    public static final String STORE_INVOKER_ID = "storeInvokerId";
    public static final String REGISTRY = "registry";
    public static final String SOURCE = "source";
    public static final String SOURCE_WORKSPACE_ENTITIES = "workspaceEntities";
    public static final String SOURCE_ENTITIES = "entities";
    public static final String FIELDS_PROPERTIES = "fieldsProperties";
    public static final String ENTITY_TYPE_DOMAIN = "entityTypeDomain";
    public static final String INVOKE_AS_USER = "invokeAsUser";
    public static final String ALWAYS_SYNTHESIZE_IN_TEST_MODE = "alwaysSynthesizeInTestMode";
    public static final String HAS_ENTITY_REFERENCE = "hasEntityReference";

    // Standard ObjectMapper for general use
    public static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    // ObjectMapper configured to ignore unknown properties
    public static final ObjectMapper LENIENT_OBJECT_MAPPER = createLenientObjectMapper();

    private Constants() {
        // Private constructor to prevent instantiation of utility class.
    }

    private static ObjectMapper createLenientObjectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        return mapper;
    }
}
