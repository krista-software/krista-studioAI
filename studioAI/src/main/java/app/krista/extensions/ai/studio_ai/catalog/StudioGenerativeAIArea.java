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

package app.krista.extensions.ai.studio_ai.catalog;

import app.krista.extension.executor.ExtensionResponse;
import app.krista.extension.executor.Invoker;
import app.krista.extension.impl.anno.Attribute;
import app.krista.extension.impl.anno.CatalogRequest;
import app.krista.extension.impl.anno.Domain;
import app.krista.extension.impl.anno.Field;
import app.krista.extensions.ai.studio_ai.ConversationDefinitionDeserializer;
import app.krista.extensions.ai.studio_ai.StatusMessageGenerator;
import app.krista.extensions.ai.studio_ai.TestDataGenerator;
import app.krista.extensions.ai.studio_ai.TestSamplesForFieldsGenerator;
import app.krista.extensions.ai.studio_ai.constants.Constants;
import app.krista.extensions.ai.studio_ai.dto.ConversationDefinition;
import app.krista.extensions.ai.studio_ai.dto.ConversationStep;
import app.krista.extensions.ai.studio_ai.exceptions.ConfigurationException;
import app.krista.extensions.ai.studio_ai.service.*;
import app.krista.extensions.ai.studio_ai.solve_a_problem.SolveAProblemService;
import app.krista.extensions.ai.studio_ai.step_title.StepTitleGeneratorFactory;
import app.krista.extensions.ai.studio_ai.step_title.steps.BaseStepTitleGenerator;
import app.krista.extensions.ai.studio_ai.utils.AIAsyncJob;
import app.krista.extensions.ai.studio_ai.utils.AsyncJobStatus;
import app.krista.extensions.util.KeyValueStore;
import app.krista.ksdk.entities.Entities;
import app.krista.ksdk.files.FileRepository;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.kristasoft.common.holders.ThreadLocalProxy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.inject.Inject;
import javax.inject.Named;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static app.krista.extensions.ai.studio_ai.constants.Constants.*;
import static app.krista.extensions.ai.studio_ai.utils.ExtensionUtils.createErrorResponse;


@SuppressWarnings("unchecked")
@Domain(id = "catEntryDomain_c3583afc-795e-47c2-9e3e-c5588668b2bc",
        name = "AI for Studio", ecosystemId = "catEntryEcosystem_2141418b-7dd8-4c04-865e-8763ba9aadcf",
        ecosystemName = "AI",
        ecosystemVersion = "04184575-ccb7-49ee-ba56-ba9d44339357")
public class StudioGenerativeAIArea {

    private static final Logger LOGGER = LoggerFactory.getLogger(StudioGenerativeAIArea.class);
    private final Gson gson = new GsonBuilder().registerTypeAdapter(ConversationDefinition.class,
            new ConversationDefinitionDeserializer()).create();

    private final KeyValueStore keyValueStore;
    private final ExecutorService executorService = Executors.newFixedThreadPool(10);
    private final Invoker self;
    private final FileRepository fileRepository;
    private final Entities registry;

    @Inject
    public StudioGenerativeAIArea(@Named("self") Invoker self,
                                  KeyValueStore keyValueStore, FileRepository fileRepository, Entities registry) {
        this.keyValueStore = keyValueStore;
        this.self = self;
        this.fileRepository = fileRepository;
        this.registry = registry;
    }

    @CatalogRequest(id = "localDomainRequest_1697b2fe-947a-4eb7-9e87-5bc24d482094",
            name = "Generate Step JSON",
            description = "Generates Step using query",
            area = "Studio Generative AI",
            type = CatalogRequest.Type.CHANGE_SYSTEM)
    @Field.Text(name = "Generated Step JSON", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {})
    public ExtensionResponse generateStepJSON(
            @Field.Text(name = "Query", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String query,
            @Field.Text(name = "Conversation Definition", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String conversationDefinition,
            @Field.Text(name = "Step JSON", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String stepJSON,
            @Field.Text(name = "Step Type", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String stepType,
            @Field.Text(name = "Options", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String options,
            @Field.Text(name = "Previous Step ID", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String previousStepID) {
        try {
            validateLLMConfiguration();
            LOGGER.info("Generating Step JSON for query: {}", query);
            LLMService llmService = LLMService.getInstance(self, fileRepository);
            String conversationStepJson = generateStep(query, conversationDefinition, stepJSON, stepType, options, llmService, previousStepID);
            return new ExtensionResponse(ExtensionResponse.Result.SUCCESS, Map.of("Generated Step JSON", conversationStepJson),
                    null, null, null);
        } catch (Exception cause) {
            LOGGER.error("Error generating Step JSON: {}", cause.getMessage());
            return new ExtensionResponse(ExtensionResponse.Result.SUCCESS, Map.of("Generated Step JSON", stepJSON),
                    null, null, null);
        }
    }

    /**
     * Generates a conversation step JSON based on the provided query and context.
     * If the generated step lacks a title, automatically generates one using the StepJSONService.
     *
     * @param query                  the natural language query describing the desired step
     * @param conversationDefinition JSON string containing the conversation definition
     * @param stepJSON               the current step JSON to be enhanced or modified
     * @param stepType               the type of step to generate (e.g., "Ask a Person", "Ask a System")
     * @param options                JSON string containing generation options
     * @param llmService             the LLM service instance for AI-powered generation
     * @param previousStepID         the ID of the previous step in the conversation flow
     * @return the generated step JSON as a string, including a title if one was missing
     */
    private String generateStep(String query, String conversationDefinition, String stepJSON, String stepType, String options, LLMService llmService, String previousStepID) {
        LOGGER.info("Generating Step JSON for query: {}", query);
        StepJSONService stepJSONService = new StepJSONService(gson, llmService, query, conversationDefinition, stepJSON,
                stepType, options, previousStepID, registry);
        String conversationStepJson = stepJSONService.generateStepJSON();
        ConversationStep step = gson.fromJson(conversationStepJson, ConversationStep.class);
        if (step.getTitle() == null || step.getTitle().isBlank()) {
            conversationStepJson = stepJSONService.handleStepTitle(conversationStepJson);
        }
        return conversationStepJson;
    }

    @CatalogRequest(id = "localDomainRequest_57494b3c-79ff-471e-9e79-92c9af0032f0",
            name = "Generate Step Title",
            description = "Generate conversation step title",
            area = "Studio Generative AI",
            type = CatalogRequest.Type.CHANGE_SYSTEM)
    @Field.Text(name = "Generated Step Title", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {})
    public ExtensionResponse generateStepTitle(
            @Field.Text(name = "Conversation Definition", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String conversationDefinition,
            @Field.Text(name = "Step JSON", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String stepJSON,
            @Field.Text(name = "Options", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String options) {
        try {
            LOGGER.info("Generating Step Title");
            validateLLMConfiguration();
            Map<String, Object> optionsSettings = gson.fromJson(options, Map.class);
            ConversationStep step = gson.fromJson(stepJSON, ConversationStep.class);
            ConversationDefinition conversationDef = gson.fromJson(conversationDefinition, ConversationDefinition.class);
            LLMService llmService = LLMService.getInstance(self, fileRepository);
            BaseStepTitleGenerator titleGenerator = StepTitleGeneratorFactory.getStepTitleGenerator(step, conversationDef, optionsSettings, llmService);
            String title = titleGenerator.generateStepTitle();
            // return
            return new ExtensionResponse(ExtensionResponse.Result.SUCCESS, Map.of("Generated Step Title", title),
                    null, null, null);
        } catch (Exception cause) {
            LOGGER.error("Error generating Step Title: {}", cause);
            return createErrorResponse(cause.getMessage(), ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR, Arrays.toString(cause.getStackTrace()), Map.of(Constants.ERROR_MESSAGE, cause.getMessage()));
        }
    }

    @CatalogRequest(id = "localDomainRequest_f18df778-6d7c-4460-af40-0be7ff9af514",
            name = "Generate Content for Agent",
            description = "Using generative AI, it can generate the agent's title, description, and icon, or any of these individually.",
            area = "Studio Generative AI", type = CatalogRequest.Type.CHANGE_SYSTEM)
    @Field.Text(name = "Generated Title", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {})
    @Field.Text(name = "Generated Description", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {})
    @Field.Text(name = "Generated Icon URL", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {})
    public ExtensionResponse generateContentForTopic(
            @Field.Text(name = "Content Generation Type", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String contentGenerationType,
            @Field.Text(name = "Conversations", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String conversations,
            @Field.Text(name = "Options", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String options) {
        try {
            LOGGER.info("Generating Content for Topic");
            validateLLMConfiguration();

            Map<String, Object> optionsSettings = gson.fromJson(options, Map.class);
            Map<String, Object> contentGenerationTypeMap = gson.fromJson(contentGenerationType, Map.class);
            Map<String, Object> conversationsMap = gson.fromJson(conversations, Map.class);
            LLMService llmService = LLMService.getInstance(self, fileRepository);

            validateImageGenerationSupport(contentGenerationTypeMap);

            Map<String, Object> topicContent = new TopicContentService().generateTopicContent(
                    contentGenerationTypeMap, conversationsMap, optionsSettings, llmService);
            if (topicContent.get("Generated Title") == "none" && topicContent.get("Generated Description") == null
                    && topicContent.get("Generated Icon URL") == null) {
                return createErrorResponse("No content generated", ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR, null, Map.of(Constants.ERROR_MESSAGE, "No content generated"));
            }
            return new ExtensionResponse(ExtensionResponse.Result.SUCCESS, topicContent, null, null, null);
        } catch (Exception cause) {
            LOGGER.error("Error generating Content for Topic: {}", cause);
            return createErrorResponse(cause.getMessage(), ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR, Arrays.toString(cause.getStackTrace()), Map.of(Constants.ERROR_MESSAGE, cause.getMessage()));

        }
    }

    @CatalogRequest(id = "localDomainRequest_2865352a-2cd3-4dff-bc8d-f319d2f3bd54",
            name = "Generate Test Data",
            description = "Generates test data for variables of type Text.",
            area = "Studio Generative AI",
            type = CatalogRequest.Type.CHANGE_SYSTEM)
    @Field.Text(name = "Generated Data", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {})
    public ExtensionResponse generateTestData(
            @Field.Text(name = "Field Type", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String fieldType,
            @Field.Text(name = "Field Name", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String fieldName,
            @Field.Text(name = "Context", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String context,
            @Field(name = "Total Count", type = "Number", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) Double totalCount) {
        try {
            validateLLMConfiguration();
            LLMService llmService = LLMService.getInstance(self, fileRepository);
            List<String> generated = new TestDataGenerator().generate(totalCount.intValue(), fieldType, fieldName, context, llmService);
            return new ExtensionResponse(ExtensionResponse.Result.SUCCESS, Map.of("Generated Data", GSON.toJson(generated)), null, null, null);
        } catch (Exception cause) {
            return createErrorResponse(cause.getMessage(), ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR, Arrays.toString(cause.getStackTrace()), Map.of("Generated Date", "[]"));

        }
    }

    @CatalogRequest(
            id = "localDomainRequest_e66cff12-6f25-4922-98a6-6b8a460d5ce0",
            name = "Generate Status Messages",
            description = "Generates status messages for Status Inform step",
            area = "Studio Generative AI",
            type = CatalogRequest.Type.CHANGE_SYSTEM)
    @Field.Text(name = "Generated Data", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {})
    public ExtensionResponse generateStatusMessages(
            @Field.Text(name = "Status Message", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String statusMessage,
            @Field.Text(name = "Step Type", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String stepType,
            @Field.Text(name = "Context", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String context,
            @Field(name = "Total Count", type = "Number", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) Double totalCount) {
        try {
            validateLLMConfiguration();
            LLMService llmService = LLMService.getInstance(self, fileRepository);
            List<String> generated = new StatusMessageGenerator().generate(totalCount.intValue(), stepType, statusMessage, context, llmService);
            return new ExtensionResponse(ExtensionResponse.Result.SUCCESS, Map.of("Generated Data", GSON.toJson(generated)), null, null, null);
        } catch (Exception cause) {
            return createErrorResponse(cause.getMessage(), ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR, Arrays.toString(cause.getStackTrace()), Map.of("Generated Data", "[]"));

        }
    }

    @CatalogRequest(
            id = "localDomainRequest_830c0255-06b7-4cc0-a549-765cbb46e291",
            name = "Generate Step JSON Job",
            description = "Create a Job to generate a step using AI",
            area = "Studio Generative AI",
            type = CatalogRequest.Type.CHANGE_SYSTEM)
    @Field.Text(name = "Job Id", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {})
    public ExtensionResponse generateStepJSONJob(
            @Field.Text(name = "Query", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String query,
            @Field.Text(name = "Conversation Definition", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String conversationDefinition,
            @Field.Text(name = "Step JSON", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String stepJSON,
            @Field.Text(name = "Step Type", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String stepType,
            @Field.Text(name = "Options", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String options,
            @Field.Text(name = "Previous Step ID", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String previousStepID) {
        try {
            validateLLMConfiguration();
        } catch (ConfigurationException e) {
            return createErrorResponse(e.getMessage(), ExtensionResponse.Error.ExceptionType.INPUT_ERROR, null, null);
        }
        LLMService llmService = LLMService.getInstance(self, fileRepository);
        final String jobId = "step_gen_" + UUID.randomUUID();
        AsyncDbService asyncDbService = AsyncDbService.getInstance(keyValueStore);
        asyncDbService.cleanUp();
        asyncDbService.put(jobId, new AIAsyncJob(AsyncJobStatus.PENDING, stepJSON));
        Map<Class<?>, Object> threadLocalAll = ThreadLocalProxy.getAll();
        executorService.submit(() -> {
            Map<Class<?>, Object> threadLocal2 = ThreadLocalProxy.getAll();
            try {
                ThreadLocalProxy.setAll(threadLocalAll);
                String step = generateStep(query, conversationDefinition, stepJSON, stepType, options, llmService, previousStepID);
                asyncDbService.put(jobId, new AIAsyncJob(AsyncJobStatus.COMPLETE, step));
            } catch (Exception cause) {
                LOGGER.error("Error generating Step JSON Job: {}", cause);
                asyncDbService.put(jobId, new AIAsyncJob(AsyncJobStatus.FAILED, stepJSON));
            } finally {
                ThreadLocalProxy.setAll(threadLocal2);
            }
        });
        return new ExtensionResponse(ExtensionResponse.Result.SUCCESS, Map.of("Job Id", jobId), null, null, null);
    }

    @CatalogRequest(id = "localDomainRequest_8ec7d165-2971-4ae8-96f9-bcb31a381da9",
            name = "Get Job Result",
            description = "Get result from job ID",
            area = "Studio Generative AI",
            type = CatalogRequest.Type.QUERY_SYSTEM)
    @Field.Text(name = "Status", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {})
    @Field.Text(name = "Generated result", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {})
    public ExtensionResponse getJobResult(
            @Field.Text(name = "Job Id", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String jobId) {
        try {
            validateLLMConfiguration();
            AsyncDbService asyncDbService = AsyncDbService.getInstance(keyValueStore);
            if (asyncDbService.present(jobId)) {
                AIAsyncJob job = asyncDbService.get(jobId);
                AsyncJobStatus status = job.getStatus();
                return switch (status) {
                    case COMPLETE -> {
                        asyncDbService.remove(jobId);
                        yield createResponse(AsyncJobStatus.COMPLETE.name(), job.getResponse());
                    }
                    case PENDING -> createResponse(AsyncJobStatus.PENDING.name(), job.getResponse());
                    default -> {
                        asyncDbService.remove(jobId);
                        yield createResponse(AsyncJobStatus.FAILED.name(), job.getResponse());
                    }
                };
            }
            return createResponse(AsyncJobStatus.FAILED.name(), null);
        } catch (Exception exception) {
            return createResponse(AsyncJobStatus.FAILED.name(), null);
        }
    }

    @CatalogRequest(
            id = "localDomainRequest_b970f60c-69c8-4c20-8d7d-4c7cfe3e6504",
            name = "Generate Content for Conversation",
            description = "Using Generative AI, it can generate a conversation's title, description, icon, or any of these individually.",
            area = "Studio Generative AI",
            type = CatalogRequest.Type.CHANGE_SYSTEM)
    @Field.Text(name = "Generated Title", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {})
    @Field.Text(name = "Generated Description", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {})
    @Field.Text(name = "Generated Icon URL", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {})
    public ExtensionResponse generateContentForConversation(
            @Field.Text(name = "Content Generation Type", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String contentGenerationType,
            @Field.Text(name = "Conversations", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String conversations,
            @Field.Text(name = "Options", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String options) {
        try {
            LOGGER.info("Generating Content for Conversation");
            validateLLMConfiguration();
            Map<String, Object> optionsSettings = gson.fromJson(options, Map.class);
            Map<String, Object> contentGenerationTypeMap = gson.fromJson(contentGenerationType, Map.class);
            LLMService llmService = LLMService.getInstance(self, fileRepository);

            validateImageGenerationSupport(contentGenerationTypeMap);

            Map<String, Object> conversationContent = new ConversationContentService().generateConversationContent(
                    gson, contentGenerationTypeMap, conversations, optionsSettings, llmService);

            if (conversationContent.get("Generated Title") == "none" && conversationContent.get("Generated Description") == null
                    && conversationContent.get("Generated Icon URL") == null) {
                return createErrorResponse("No content generated", ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR, null, Map.of(Constants.ERROR_MESSAGE, "No content generated"));
            }

            return new ExtensionResponse(ExtensionResponse.Result.SUCCESS, conversationContent, null, null, null);
        } catch (Exception cause) {
            LOGGER.error("Error generating conversation contents: {}", cause);
            return createErrorResponse(cause.getMessage(), ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR, Arrays.toString(cause.getStackTrace()), Map.of(Constants.ERROR_MESSAGE, cause.getMessage()));
        }
    }

    @CatalogRequest(
            id = "localDomainRequest_38986b4e-90ca-4d47-960a-c717d338c45a",
            name = "Generate Image",
            description = "Using generative AI, it can generate the images.",
            area = "Studio Generative AI",
            type = CatalogRequest.Type.CHANGE_SYSTEM)
    @Field.Text(name = "Generated Image URL", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {})
    public ExtensionResponse generateImage(
            @Field.Text(name = "Content", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String content,
            @Field.Desc(name = "Options", type = "{ Key: Text, Value: Text }", required = false) Map<String, Object> options) {
        try {
            validateImageGenerationSupport();
            LLMService llmService = LLMService.getInstance(self, fileRepository);
            String imageUrl = llmService.generateImageFromLLM(content);
            return new ExtensionResponse(ExtensionResponse.Result.SUCCESS, Map.of("Generated Image URL", imageUrl), null, null, null);
        } catch (ConfigurationException cause) {
            return createErrorResponse(cause.getMessage(), ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR, Arrays.toString(cause.getStackTrace()), Map.of(Constants.ERROR_MESSAGE, cause.getMessage()));
        } catch (Exception cause) {
            throw new RuntimeException("Failed to generate image");
        }
    }

    @CatalogRequest(
            id = "localDomainRequest_b7bcf6b1-318e-47ce-9536-8f55a868a4d7",
            name = "Solve A Problem",
            description = "Generates meaningful output values based on a problem statement, input variables, and expected output definitions.",
            area = "Studio Generative AI",
            type = CatalogRequest.Type.QUERY_SYSTEM)
    @Field.Text(name = "Generated response", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {})
    public ExtensionResponse solveAProblem(
            @Field.Text(name = "Query", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String query,
            @Field.Text(name = "Input variables", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String inputVariables,
            @Field.Text(name = "Expected outputs", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String expectedOutputs) {
        LOGGER.info("Solve a problem initiated with Query: {}, Input Variables: {}, Expected Outputs: {}", query, inputVariables, expectedOutputs);
        try {
            validateLLMConfiguration();
            LLMService llmService = LLMService.getInstance(self, fileRepository);
            SolveAProblemService service = new SolveAProblemService(fileRepository, llmService);
            return service.solve(query, inputVariables, expectedOutputs);
        } catch (Exception cause) {
            return createErrorResponse(cause.getMessage(), ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR, Arrays.toString(cause.getStackTrace()), Map.of("Generated Date", "[]"));
        }
    }


    @CatalogRequest(
            id = "localDomainRequest_278c4c00-e68b-40e8-92af-64e4ff685500",
            name = "Generate Test Samples For Fields",
            description = "Generates realistic test data samples for each specified field based on its type.",
            area = "Studio Generative AI",
            type = CatalogRequest.Type.QUERY_SYSTEM)
    @Field.Text(name = "Generated Test Samples", required = false, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {})
    public ExtensionResponse generateTestSamplesForFields(
            @Field.Text(name = "Field Variables", required = true, attributes = {@Attribute(name = "visualWidth", value = "S")}, options = {}) String fieldVariables) {
        try {
            validateLLMConfiguration();
            LLMService llmService = LLMService.getInstance(self, fileRepository);
            String generated = new TestSamplesForFieldsGenerator(llmService).generate(fieldVariables);
            return new ExtensionResponse(ExtensionResponse.Result.SUCCESS, Map.of("Generated Test Samples", generated), null, null, null);
        } catch (Exception cause) {
            return createErrorResponse(cause.getMessage(), ExtensionResponse.Error.ExceptionType.SYSTEM_ERROR, Arrays.toString(cause.getStackTrace()), Map.of("Generated Date", "[]"));
        }
    }


    /**
     * Creates a standardized extension response for async job status queries.
     *
     * @param status the current status of the job (e.g., "COMPLETE", "PENDING", "FAILED")
     * @param result the generated result from the job, or null if not yet complete
     * @return an ExtensionResponse containing the status and result
     */
    private ExtensionResponse createResponse(String status, String result) {
        Map<String, Object> response = new HashMap<>();
        response.put("Status", status);
        response.put("Generated result", result);
        return new ExtensionResponse(ExtensionResponse.Result.SUCCESS, response, null, null, null);
    }

    /**
     * Validates that Primary LLM and API Key are configured.
     * Primary LLM is required. Fallback LLM is optional.
     *
     * @throws ConfigurationException if Primary LLM is not configured properly
     */
    private void validateLLMConfiguration() throws ConfigurationException {
        if (self == null || self.getAttributes() == null) {
            throw new ConfigurationException("StudioAI extension is not properly initialized. Please configure the extension.");
        }

        Map<String, Object> attributes = self.getAttributes();

        // Check Primary LLM configuration (required)
        Object primaryLLM = attributes.get(PRIMARY_LLM);
        Object primaryApiKey = attributes.get(PRIMARY_LLM_API_KEY);

        boolean hasPrimaryLLM = primaryLLM != null && !primaryLLM.toString().trim().isEmpty();
        boolean hasPrimaryApiKey = primaryApiKey != null && !primaryApiKey.toString().trim().isEmpty();

        // Primary LLM must be configured
        if (!hasPrimaryLLM || !hasPrimaryApiKey) {
            throw new ConfigurationException("Primary LLM is not configured. Please configure Primary LLM and API Key in the StudioAI extension setup page.");
        }
    }

    /**
     * Validates that image generation is supported (OpenAI is configured).
     * Image generation is only supported by OpenAI (DALL-E).
     * Checks Primary LLM first (required), then Fallback LLM (optional).
     *
     * @throws ConfigurationException if OpenAI is not configured for image generation
     */
    private void validateImageGenerationSupport() throws ConfigurationException {
        if (self == null || self.getAttributes() == null) {
            throw new ConfigurationException("StudioAI extension is not properly initialized. Please configure the extension.");
        }

        Map<String, Object> attributes = self.getAttributes();

        // Check if Primary LLM is OpenAI (required)
        Object primaryLLM = attributes.get(PRIMARY_LLM);
        Object primaryApiKey = attributes.get(PRIMARY_LLM_API_KEY);

        boolean isPrimaryOpenAI = primaryLLM != null && OPENAI.equals(primaryLLM.toString().trim());
        boolean hasPrimaryApiKey = primaryApiKey != null && !primaryApiKey.toString().trim().isEmpty();

        // If Primary is OpenAI with API key, image generation is supported
        if (isPrimaryOpenAI && hasPrimaryApiKey) {
            return;
        }

        // Check if Fallback LLM is OpenAI (optional)
        Object fallbackLLM = attributes.get(FALLBACK_LLM);
        Object fallbackApiKey = attributes.get(FALLBACK_LLM_API_KEY);

        boolean isFallbackOpenAI = fallbackLLM != null && OPENAI.equals(fallbackLLM.toString().trim());
        boolean hasFallbackApiKey = fallbackApiKey != null && !fallbackApiKey.toString().trim().isEmpty();

        // If Fallback is OpenAI with API key, image generation is supported
        if (isFallbackOpenAI && hasFallbackApiKey) {
            return;
        }

        // Neither Primary nor Fallback is OpenAI
        throw new ConfigurationException("Image generation requires OpenAI to be configured. Please set Primary LLM or Fallback LLM to 'OpenAI' with a valid API Key in the StudioAI extension setup page.");
    }

    /**
     * Validates image generation support for content generation.
     * If icon generation is requested along with other content types, disables icon generation
     * if OpenAI is not configured.
     *
     * @param contentGenerationTypeMap map indicating which content types to generate (title, description, icon)
     * @throws ConfigurationException if icon-only generation is requested but OpenAI is not configured
     */
    private void validateImageGenerationSupport(Map<String, Object> contentGenerationTypeMap) throws ConfigurationException {
        if ((boolean) contentGenerationTypeMap.get(Constants.ICON) && !(boolean) contentGenerationTypeMap.get(DESCRIPTION) && !(boolean) contentGenerationTypeMap.get(TITLE)) {
            // Icon-only generation - strict validation
            validateImageGenerationSupport();
        } else {
            // Icon with other content - disable icon if OpenAI not configured
            try {
                validateImageGenerationSupport();
            } catch (ConfigurationException e) {
                LOGGER.warn("Image generation not available, disabling icon generation: {}", e.getMessage());
                contentGenerationTypeMap.put(Constants.ICON, false);
            }
        }
    }


}
