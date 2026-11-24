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

package app.krista.extensions.ai.studio_ai.solveAProblem.suite;

import app.krista.extension.executor.ExtensionResponse;
import app.krista.extension.executor.Invoker;
import app.krista.extensions.ai.studio_ai.catalog.StudioGenerativeAIArea;
import app.krista.extensions.ai.studio_ai.config.TestConfiguration;
import app.krista.extensions.ai.studio_ai.service.LLMService;
import app.krista.extensions.ai.studio_ai.solveAProblem.suite.base.TestDataBuilder;
import app.krista.extensions.util.KeyValueStore;
import app.krista.ksdk.entities.Entities;
import app.krista.ksdk.files.FileRepository;
import app.krista.ksdk.workspace.CatalogRequestEntityService;
import app.krista.ksdk.workspace.ConversationProvider;
import app.krista.ksdk.workspace.Workspace;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * <b>Catalog Layer Integration Test</b>
 *
 * <p>Tests the full catalog request flow by calling {@code StudioGenerativeAIArea.solveAProblem()}
 * directly — the same method invoked by the Krista platform when a user triggers the catalog request.</p>
 *
 * <p>Our main suite calls {@code service.solve()} directly, skipping the catalog layer. This test
 * ensures the catalog-level code (annotations, field declarations, dependency injection wiring,
 * error handling) works correctly.</p>
 *
 * <p><b>Mock-only by design:</b> Real LLM calls would duplicate what LlmProviderParityTest already does.
 * The point here is the catalog layer, not the LLM.</p>
 */
@Tag("solve-a-problem")
class CatalogLayerIntegrationTest {

    private static final Logger LOGGER = LoggerFactory.getLogger(CatalogLayerIntegrationTest.class);
    private static final Gson GSON = new Gson();

    @Mock private Invoker self;
    @Mock private KeyValueStore keyValueStore;
    @Mock private FileRepository fileRepository;
    @Mock private Entities registry;
    @Mock private CatalogRequestEntityService catalogRequestEntityService;
    @Mock private Workspace workspace;
    @Mock private ConversationProvider conversationProvider;

    private AutoCloseable mocks;
    private StudioGenerativeAIArea catalogArea;

    @BeforeEach
    void setUp(TestInfo testInfo) {

        LOGGER.info("Starting catalog integration test: {}", testInfo.getDisplayName());
        mocks = MockitoAnnotations.openMocks(this);
        resetSingleton(LLMService.class);

        // Set up the Invoker with Claude API key — validateLLMConfiguration reads these
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("Primary LLM", "Claude");
        attributes.put("Primary LLM API Key", TestConfiguration.getInstance().getClaudeApiKey());
        when(self.getAttributes()).thenReturn(attributes);

        // Instantiate the catalog class with all mock dependencies
        catalogArea = new StudioGenerativeAIArea(
                self, keyValueStore, fileRepository, registry,
                catalogRequestEntityService, workspace, conversationProvider);
    }

    @AfterEach
    void tearDown() throws Exception {

        // Shutdown the catalog area to stop the background cleanup scheduler
        if (catalogArea != null) {
            catalogArea.shutdown();
        }
        if (mocks != null) {
            mocks.close();
        }
    }

    /**
     * Integration test: calls {@code solveAProblem()} on the catalog class directly (not via service.solve()).
     *
     * <p>This verifies:
     * <ul>
     *   <li>The {@code @CatalogRequest} annotation doesn't break the method signature</li>
     *   <li>{@code @Field.Text} parameters are accepted as plain String args</li>
     *   <li>{@code validateLLMConfiguration()} passes with properly configured Invoker</li>
     *   <li>{@code LLMService.getInstance()} creates a working singleton</li>
     *   <li>The full {@code service.solve()} chain completes</li>
     *   <li>Response structure matches what tests via service.solve() expect</li>
     * </ul>
     * </p>
     */
    @Test
    void catalogLayer_solveAProblemEntryPoint_returnsValidResponse() {

        String input = TestDataBuilder.wrapArray(
                TestDataBuilder.inputVariable("a", "Number", 40),
                TestDataBuilder.inputVariable("b", "Number", 40));
        String expected = TestDataBuilder.wrapArray(
                TestDataBuilder.expectedOutput("sum", "Number"));

        // This hits the REAL Claude API because the catalog layer uses the real LLMService singleton.
        // Unlike service.solve() tests, we can't mock LLMService here — it's initialized inside the catalog.
        ExtensionResponse response = catalogArea.solveAProblem(
                "What is <variable>a</variable> + <variable>b</variable>?", input, expected, null);

        assertEquals(ExtensionResponse.Result.SUCCESS, response.getResult(),
                "Catalog layer must return SUCCESS. Error: " +
                        (response.getError() != null ? response.getError().getErrorMessage() : "none"));

        // Parse the response and verify structure
        String generatedResponse = (String) response.getResponseValue().get("Generated response");
        assertNotNull(generatedResponse, "'Generated response' must be present in response value map");

        JsonObject json = GSON.fromJson(generatedResponse, JsonObject.class);
        assertTrue(json.has("outputVariables"), "Response JSON must have outputVariables");
        assertTrue(json.has("confidenceScore"), "Response JSON must have confidenceScore");

        // The answer must be correct (40 + 40 = 80)
        double sum = json.getAsJsonArray("outputVariables").get(0).getAsJsonObject()
                .get("value").getAsDouble();
        assertEquals(80, Math.round(sum), "40 + 40 must equal 80 via catalog layer");
    }

    /**
     * Verifies the catalog layer returns a proper FAILURE response when given invalid input,
     * rather than propagating an exception.
     */
    @Test
    void catalogLayer_invalidInput_returnsFailureResponse() {

        // Malformed JSON input
        ExtensionResponse response = catalogArea.solveAProblem(
                "Test query", "this is not valid json", "[]", null);

        assertEquals(ExtensionResponse.Result.FAILURE, response.getResult(),
                "Invalid JSON must return FAILURE, not throw. Got: " + response.getResult());
        assertNotNull(response.getError(), "FAILURE response must have an Error");
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private static void resetSingleton(Class<?> clazz) {

        try {
            for (Field field : clazz.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) && !Modifier.isFinal(field.getModifiers())) {
                    field.setAccessible(true);
                    field.set(null, null);
                }
            }
        } catch (Exception e) {
            LOGGER.warn("Could not reset singleton for {}: {}", clazz.getName(), e.getMessage());
        }
    }
}
