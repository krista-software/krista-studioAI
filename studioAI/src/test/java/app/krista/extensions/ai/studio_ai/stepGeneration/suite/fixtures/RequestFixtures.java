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

package app.krista.extensions.ai.studio_ai.stepGeneration.suite.fixtures;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pre-built catalog request descriptors matching the shape captured from real workspaces and
 * documented in {@code STEPS_REFERENCE.md §5}.
 *
 * <p>The catalog method's {@code options.requests} parameter is a map keyed by request key in the
 * form {@code localDomainRequest_<requestId>_INV_<invokerId>}. Each value carries the request's
 * input parameters, output parameters, extension name, and request type.</p>
 *
 * <p>Pre-built constants represent the most common shapes encountered in production workspaces.
 * Tests that need invented shapes use {@link #builder(String)}.</p>
 */
public final class RequestFixtures {

    public static final String STUDIO_AI_INVOKER_ID = "INV_test_studioai_0001";
    public static final String GMAIL_INVOKER_ID = "INV_test_gmail_0001";

    public static final String REQUEST_TYPE_QUERY_SYSTEM = "QUERY_SYSTEM";
    public static final String REQUEST_TYPE_CHANGE_SYSTEM = "CHANGE_SYSTEM";
    public static final String REQUEST_TYPE_WAIT_FOR_EVENT = "WAIT_FOR_EVENT";

    private RequestFixtures() {

    }

    /**
     * Builds a Gmail "Fetch Latest Mail" request — a representative {@code QUERY_SYSTEM} request
     * with no inputs and a single {@code EntityReference} output pointing at Mail Details.
     *
     * @return key + request map ready to drop into options
     */
    public static Map.Entry<String, Map<String, Object>> gmailFetchLatestMail() {

        String requestId = "localDomainRequest_test_gmail_fetch_latest_0001";
        return entry(requestId, GMAIL_INVOKER_ID, builder("Fetch Latest Mail")
                .withInvokerId(GMAIL_INVOKER_ID)
                .withExtensionName("Gmail Extension")
                .withRequestId(requestId)
                .withRequestType(REQUEST_TYPE_QUERY_SYSTEM)
                .withOutput("New Email", "com.krista.fields.EntityReference")
                .build());
    }

    /**
     * Builds a Gmail "Fetch Mail Details By Query" request — {@code QUERY_SYSTEM} with one Text
     * input and a List-of-EntityReference output.
     *
     * @return key + request map ready to drop into options
     */
    public static Map.Entry<String, Map<String, Object>> gmailFetchMailByQuery() {

        String requestId = "localDomainRequest_test_gmail_fetch_by_query_0001";
        return entry(requestId, GMAIL_INVOKER_ID, builder("Fetch Mail Details By Query")
                .withInvokerId(GMAIL_INVOKER_ID)
                .withExtensionName("Gmail Extension")
                .withRequestId(requestId)
                .withRequestType(REQUEST_TYPE_QUERY_SYSTEM)
                .withInput("Query", "com.krista.fields.Text")
                .withOutput("Mails", "com.krista.fields.List")
                .build());
    }

    /**
     * Builds a generic wait-for-event request used by System Trigger tests.
     *
     * @param requestName the request's display name
     * @return key + request map ready to drop into options
     */
    public static Map.Entry<String, Map<String, Object>> waitForEvent(String requestName) {

        String slug = requestName.replaceAll("[^A-Za-z0-9]", "_").toLowerCase();
        String requestId = "localDomainRequest_test_event_" + slug + "_0001";
        return entry(requestId, GMAIL_INVOKER_ID, builder(requestName)
                .withInvokerId(GMAIL_INVOKER_ID)
                .withExtensionName("Gmail Extension")
                .withRequestId(requestId)
                .withRequestType(REQUEST_TYPE_WAIT_FOR_EVENT)
                .build());
    }

    /**
     * Returns a request builder for tests that need shapes the pre-built fixtures don't provide.
     *
     * @param requestName the request's display name
     * @return a new builder
     */
    public static RequestBuilder builder(String requestName) {

        return new RequestBuilder(requestName);
    }

    /**
     * Returns the canonical map-entry shape for {@code options.requests}: key is
     * {@code localDomainRequest_<id>_INV_<invokerId>}.
     *
     * @param requestId the request's local id
     * @param invokerId the invoker id
     * @param request   the request descriptor
     * @return a map entry
     */
    public static Map.Entry<String, Map<String, Object>> entry(String requestId, String invokerId,
                                                                 Map<String, Object> request) {

        String key = requestId + "_" + invokerId;
        return Map.entry(key, request);
    }

    /** Programmatic builder for synthesised requests. */
    public static final class RequestBuilder {

        private final Map<String, Object> top = new LinkedHashMap<>();
        private final Map<String, Object> request = new LinkedHashMap<>();
        private final Map<String, Map<String, Object>> inputs = new LinkedHashMap<>();
        private final List<Map<String, Object>> inputParameters = new ArrayList<>();
        private final List<Map<String, Object>> outputParameters = new ArrayList<>();
        private String invokerId = STUDIO_AI_INVOKER_ID;
        private String extensionName = "StudioAI";
        private String requestId = "localDomainRequest_test_synth_0001";
        private String requestType = REQUEST_TYPE_CHANGE_SYSTEM;
        private final String requestName;

        private RequestBuilder(String requestName) {

            this.requestName = requestName;
            request.put("name", requestName);
        }

        /**
         * Sets the invoker id this request is bound to.
         *
         * @param invokerId invoker id
         * @return this builder
         */
        public RequestBuilder withInvokerId(String invokerId) {

            this.invokerId = invokerId;
            return this;
        }

        /**
         * Sets the extension display name.
         *
         * @param extensionName extension name
         * @return this builder
         */
        public RequestBuilder withExtensionName(String extensionName) {

            this.extensionName = extensionName;
            return this;
        }

        /**
         * Sets the request's local id.
         *
         * @param requestId local id
         * @return this builder
         */
        public RequestBuilder withRequestId(String requestId) {

            this.requestId = requestId;
            return this;
        }

        /**
         * Sets the request type.
         *
         * @param requestType {@code QUERY_SYSTEM}, {@code CHANGE_SYSTEM}, or {@code WAIT_FOR_EVENT}
         * @return this builder
         */
        public RequestBuilder withRequestType(String requestType) {

            this.requestType = requestType;
            return this;
        }

        /**
         * Adds an input parameter to the request.
         *
         * @param name input name
         * @param type fully qualified field type
         * @return this builder
         */
        public RequestBuilder withInput(String name, String type) {

            Map<String, Object> input = new LinkedHashMap<>();
            input.put("name", name);
            input.put("type", type);
            inputs.put(name, input);
            inputParameters.add(parameter(name, type));
            return this;
        }

        /**
         * Adds an output parameter to the request.
         *
         * @param name output name
         * @param type fully qualified field type
         * @return this builder
         */
        public RequestBuilder withOutput(String name, String type) {

            outputParameters.add(parameter(name, type));
            return this;
        }

        /**
         * Builds the request descriptor.
         *
         * @return the assembled map
         */
        public Map<String, Object> build() {

            top.put("invokerId", invokerId);
            top.put("inputs", inputs);
            top.put("requestName", requestName);
            top.put("extensionName", extensionName);
            request.put("localId", requestId);
            request.put("description", requestName);
            request.put("write", false);
            request.put("inputParameters", inputParameters);
            request.put("outputParameters", outputParameters);
            request.put("request_type", requestType);
            top.put("request", request);
            return top;
        }

        private Map<String, Object> parameter(String name, String type) {

            Map<String, Object> param = new LinkedHashMap<>();
            param.put("type", "com.krista.net.model.catalog.Parameter");
            param.put("name", name);
            param.put("valueType", type);
            return param;
        }
    }
}
