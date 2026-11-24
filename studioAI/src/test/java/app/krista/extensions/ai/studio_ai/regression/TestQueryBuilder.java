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

package app.krista.extensions.ai.studio_ai.regression;

import app.krista.extensions.ai.studio_ai.dto.AIContextVariable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds test queries and context-variable lists for regression scenarios.
 *
 * <p>Centralises query strings so that the same scenario text appears in exactly
 * one place. When a prompt change causes the LLM to misinterpret a query, finding
 * which tests use that query becomes trivial.</p>
 *
 * <h3>Naming convention</h3>
 * <ul>
 *   <li>Methods that return query strings are prefixed with {@code query}.</li>
 *   <li>Methods that return variable lists are prefixed with {@code vars}.</li>
 *   <li>Methods that return an options map are prefixed with {@code options}.</li>
 * </ul>
 */
public final class TestQueryBuilder {

    private TestQueryBuilder() {
        // utility class
    }

    // -----------------------------------------------------------------------
    // Query strings — Analysis Phase (Phase 1)
    // -----------------------------------------------------------------------

    /**
     * A minimal, unambiguous Ask A Person query that should always resolve to SUMMARY
     * without needing any clarifying questions.
     *
     * @return deterministic Phase 1 query for Ask A Person
     */
    public static String queryAskAPersonSimple() {
        return "Ask the user for their email address and provide two paths: Confirm and Cancel";
    }

    /**
     * An Ask A Person query that requests a date field with the {@code allowPast=false}
     * constraint to verify attribute propagation.
     *
     * @return Phase 1 query exercising date field attributes
     */
    public static String queryAskAPersonWithDateAttribute() {
        return "Ask the user for their appointment date (must not be in the past) and provide Continue and Cancel paths";
    }

    /**
     * An Ask A Person query that requests multiple field types (Text, Number, Email)
     * to exercise multi-variable generation.
     *
     * @return Phase 1 query requesting multiple field types
     */
    public static String queryAskAPersonMultipleFields() {
        return "Ask the user for their full name, age, and email address with Submit and Cancel paths";
    }

    /**
     * An Ask A Person query that is intentionally vague to probe whether the LLM
     * asks a USER clarifying question.
     *
     * @return intentionally vague Phase 1 query
     */
    public static String queryAskAPersonVague() {
        return "Ask user something";
    }

    /**
     * An Ask A Person query that requests a calculated pre-processing step before
     * collecting user input — should trigger an inlineManageInfo block.
     *
     * @return Phase 1 query that should trigger inline ManageInfo detection
     */
    public static String queryAskAPersonWithInlineManageInfo() {
        return "Calculate the total price first, then ask the user to confirm the order with Confirm and Cancel paths";
    }

    /**
     * A minimal, unambiguous Inform A Person query that should always resolve to SUMMARY.
     *
     * @return deterministic Phase 1 query for Inform A Person
     */
    public static String queryInformAPersonSimple() {
        return "Inform the customer that their order has been shipped";
    }

    /**
     * A minimal Manage Information query that should produce a FIELD_CONTEXT operation.
     *
     * @return Phase 1 query for ManageInfo FIELD_CONTEXT
     */
    public static String queryManageInfoFieldContext() {
        return "Set the status field to Active";
    }

    /**
     * A Manage Information query that references a calculation, targeting AI_ASSIST.
     *
     * @return Phase 1 query for ManageInfo AI_ASSIST
     */
    public static String queryManageInfoAiAssist() {
        return "Calculate the discount amount based on the customer tier and store it in discountAmount";
    }

    /**
     * A minimal Make A Decision query with clearly stated branching conditions.
     *
     * @return deterministic Phase 1 query for Make A Decision
     */
    public static String queryMakeADecisionSimple() {
        return "If the order total is greater than 1000, route to Premium Processing, otherwise route to Standard Processing";
    }

    /**
     * A minimal Loop query over a list variable.
     *
     * @return deterministic Phase 1 query for Loop
     */
    public static String queryLoopSimple() {
        return "For each item in the orderItems list, process the item and update its status";
    }

    /**
     * A minimal Ask A System query.
     *
     * @return deterministic Phase 1 query for Ask A System
     */
    public static String queryAskASystemSimple() {
        return "Get the customer profile data from the CRM system";
    }

    /**
     * A minimal System Trigger query.
     *
     * @return deterministic Phase 1 query for System Trigger
     */
    public static String querySystemTriggerSimple() {
        return "Trigger when a new order is received from the e-commerce platform";
    }

    /**
     * A minimal Person Makes A Request query.
     *
     * @return deterministic Phase 1 query for Person Makes A Request
     */
    public static String queryPersonMakesRequestSimple() {
        return "Allow the employee to submit a vacation request by providing start date, end date, and reason";
    }

    // -----------------------------------------------------------------------
    // Query strings — Generation Phase (Phase 2)
    // -----------------------------------------------------------------------

    /**
     * A confirmed summary query for Ask A Person with a text field.
     *
     * @return Phase 2 query for Ask A Person text field
     */
    public static String queryAskAPersonGenText() {
        return "Ask the user for their full name and provide Submit and Cancel paths";
    }

    /**
     * A confirmed summary query for Ask A Person with a number field and min value.
     *
     * @return Phase 2 query for Ask A Person number field with minValue
     */
    public static String queryAskAPersonGenNumberWithMin() {
        return "Ask the user for their age (minimum 18) and provide Continue and Cancel paths";
    }

    /**
     * A confirmed summary query for Manage Information with a CREATE operation.
     *
     * @return Phase 2 query for ManageInfo CREATE
     */
    public static String queryManageInfoCreate() {
        return "Create a text variable customerStatus with value Active";
    }

    /**
     * A confirmed summary query for Manage Information with an Entity CREATE operation.
     *
     * @return Phase 2 query for ManageInfo Entity create
     */
    public static String queryManageInfoEntityCreate() {
        return "Create a customer entity with name, email, and phone fields";
    }

    // -----------------------------------------------------------------------
    // Context variable sets
    // -----------------------------------------------------------------------

    /**
     * An empty context variable list — used for zero-context test scenarios.
     *
     * @return empty list
     */
    public static List<AIContextVariable> varsEmpty() {
        return new ArrayList<>();
    }

    /**
     * Basic workflow variables covering the most common field types.
     *
     * @return list of basic context variables
     */
    public static List<AIContextVariable> varsBasic() {
        return List.of(
                new AIContextVariable("customerName", "Text", "current", null, new ArrayList<>()),
                new AIContextVariable("orderTotal", "Number", "current", null, new ArrayList<>()),
                new AIContextVariable("orderDate", "Date", "current", null, new ArrayList<>()),
                new AIContextVariable("customerEmail", "Email", "current", null, new ArrayList<>())
        );
    }

    /**
     * Variables that include a list type to test iteration scenarios.
     *
     * @return list containing a List-typed variable
     */
    public static List<AIContextVariable> varsWithList() {
        return List.of(
                new AIContextVariable("orderItems", "List", "current", null, new ArrayList<>()),
                new AIContextVariable("customerName", "Text", "current", null, new ArrayList<>())
        );
    }

    /**
     * Variables that include price and quantity for calculation scenarios.
     *
     * @return list of numeric variables suitable for AI_ASSIST tests
     */
    public static List<AIContextVariable> varsForCalculation() {
        return List.of(
                new AIContextVariable("unitPrice", "Number", "current", null, new ArrayList<>()),
                new AIContextVariable("quantity", "Number", "current", null, new ArrayList<>()),
                new AIContextVariable("discount", "Number", "current", null, new ArrayList<>())
        );
    }

    /**
     * Variables covering diverse field types for field-type regression tests.
     *
     * @return list spanning Text, Number, Date, Email, Phone, Switch, Pick One
     */
    public static List<AIContextVariable> varsDiverseTypes() {
        return List.of(
                new AIContextVariable("fullName", "Text", "current", null, new ArrayList<>()),
                new AIContextVariable("age", "Number", "current", null, new ArrayList<>()),
                new AIContextVariable("birthDate", "Date", "current", null, new ArrayList<>()),
                new AIContextVariable("contactEmail", "Email", "current", null, new ArrayList<>()),
                new AIContextVariable("phoneNumber", "Phone", "current", null, new ArrayList<>()),
                new AIContextVariable("isActive", "Switch", "current", null, new ArrayList<>()),
                new AIContextVariable("priority", "Pick One", "current", null, new ArrayList<>())
        );
    }

    // -----------------------------------------------------------------------
    // Options builders
    // -----------------------------------------------------------------------

    /**
     * Standard roles options for steps that support role-based notifications.
     *
     * @return options with Requester, Approver, and Reviewer roles
     */
    public static Map<String, Object> optionsStandardRoles() {
        Map<String, String> roles = new HashMap<>();
        roles.put("Requester", "Requester");
        roles.put("Approver", "Approver");
        roles.put("Reviewer", "Reviewer");
        Map<String, Object> options = new HashMap<>();
        options.put("roles", roles);
        return options;
    }

    /**
     * Options for a step that requires empty requests (Ask A System, System Trigger baseline).
     *
     * @return options with an empty requests map
     */
    public static Map<String, Object> optionsEmptyRequests() {
        Map<String, Object> options = new HashMap<>();
        options.put("requests", new HashMap<String, Map<String, Object>>());
        return options;
    }

    /**
     * Options indicating that the query references an entity, which enables
     * Entity fieldType in generation prompts.
     *
     * @param entityMetadataSummary optional entity metadata from Phase 1 enrichment
     * @return options with hasEntityReference=true
     */
    public static Map<String, Object> optionsWithEntity(String entityMetadataSummary) {
        Map<String, Object> options = new HashMap<>();
        options.put("hasEntityReference", Boolean.TRUE);
        if (entityMetadataSummary != null) {
            options.put("entityMetadataSummary", entityMetadataSummary);
        }
        return options;
    }
}
