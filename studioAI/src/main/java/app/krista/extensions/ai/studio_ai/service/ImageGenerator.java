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

import app.krista.extensions.ai.studio_ai.constants.Constants;
import app.krista.ksdk.files.FileHandle;
import app.krista.ksdk.files.FileRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static javax.ws.rs.core.MediaType.APPLICATION_JSON;

/**
 * Service class for generating images using OpenAI's image-generation API
 * (currently {@code gpt-image-2}; DALL-E models have been deprecated by OpenAI).
 * Provides functionality to generate images from text prompts and save them to the file repository.
 * This class uses a singleton pattern with static configuration.
 *
 * <p>Note: This implementation uses a simple singleton pattern. The singleton instance
 * is thread-safe due to the synchronized getConnection() method, but the static fields
 */
public class ImageGenerator {
    /**
     * The OpenAI API endpoint URL for image generation
     */
    private final String endpointUrl;

    /**
     * The OpenAI API key for authentication
     */
    private final String apiKey;

    /**
     * The OpenAI image-generation model identifier used for requests.
     */
    private final String model;

    private static final Logger LOGGER = LoggerFactory.getLogger(ImageGenerator.class);

    /**
     * OpenAI API endpoint for image generation
     */
    private static final String IMAGE_COMPLETIONS = "https://api.openai.com/v1/images/generations";

    /**
     * Per-request HTTP timeout for OpenAI image generation. {@code gpt-image-2} is a reasoning
     * image model — even at {@code quality=low} the API regularly takes 30–90 seconds and can
     * exceed two minutes under load. The previous 30s ceiling was inherited from the DALL-E
     * era and is far too tight for the reasoning family.
     */
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(180);

    /**
     * TCP connect timeout — kept short since OpenAI's edge accepts connections quickly; the
     * long tail is on the response, not the handshake.
     */
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(15);

    /**
     * Shared HTTP client for connection pooling and resource efficiency
     */
    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(CONNECT_TIMEOUT)
            .build();

    /**
     * Current OpenAI image-generation model. Replaces DALL-E (deprecated).
     */
    private static final String GPT_IMAGE_2 = "gpt-image-2";

    /**
     * Per-image cost (USD) for {@link #GPT_IMAGE_2} at the configured size/quality
     * (1024x1024, low). Kept next to the model so that changing the model here also
     * updates the cost reported by telemetry — no duplicated constant elsewhere.
     */
    private static final double IMAGE_COST_USD = 0.04;

    /**
     * Quality level requested for generated images. {@code "low"} keeps cost-per-image
     * minimal; OpenAI also supports {@code "medium"}, {@code "high"}, and {@code "auto"}.
     */
    private static final String QUALITY_LOW = "low";

    /**
     * The image-generation model identifier currently configured. Exposed so telemetry can
     * label image events with the real model instead of a duplicated hard-coded string —
     * changing {@link #GPT_IMAGE_2} is automatically reflected wherever this is read.
     *
     * @return the configured image model name
     */
    public static String modelName() {

        return GPT_IMAGE_2;
    }

    /**
     * Per-image cost in USD for the configured image model, for cost telemetry.
     *
     * @return the per-image cost in USD
     */
    public static double imageCostUsd() {

        return IMAGE_COST_USD;
    }

    /**
     * Creates a new instance of ImageGenerator with the specified API key.
     *
     * @param openAIKey The OpenAI API key for authentication
     * @return A new instance of ImageGenerator
     * @throws IllegalArgumentException If the API key is null or empty
     */
    public static ImageGenerator getConnection(String openAIKey) {
        return new ImageGenerator(openAIKey);
    }

    /**
     * Creates a new ImageGenerator instance with the specified API key.
     *
     * @param openAIKey The OpenAI API key to use for image generation
     * @throws IllegalArgumentException If the API key is null or empty
     */
    public ImageGenerator(String openAIKey) {
        if (openAIKey == null || openAIKey.trim().isEmpty()) {
            throw new IllegalArgumentException("OpenAI API key cannot be null or empty");
        }
        this.endpointUrl = IMAGE_COMPLETIONS;
        this.apiKey = openAIKey;
        this.model = GPT_IMAGE_2;
    }

    /**
     * Generates an image from a text prompt using the configured OpenAI image model
     * ({@code gpt-image-2}) at {@code quality=low} to keep per-call cost low.
     *
     * <p>Returns the first item from the response so the caller can decide how to consume it
     * ({@code url} or {@code b64_json}) — gpt-image-* models emit base64 by default while
     * DALL-E models emit a URL.</p>
     *
     * @param text The text prompt describing the desired image
     * @return The first {@link ImageMetaData} from the response, or {@code null} if generation
     *         fails or the response is empty
     */
    public ImageMetaData generate(String text) {
        ImageDtoIn request = new ImageDtoIn(model, text, 1, QUALITY_LOW, "1024x1024");
        try {
            List<ImageMetaData> response = executeRequest(request);
            if (response == null || response.isEmpty()) {
                return null;
            }
            return response.get(0);
        } catch (ImageGenerationException e) {
            LOGGER.error("Failed to generate image: {}", e.getMessage(), e);
            return null;
        }
    }

    /**
     * Executes the HTTP request to generate an image.
     *
     * @param requestBody The request body containing image generation parameters.
     * @return A list of ImageMetaData containing the generated image details.
     * @throws ImageGenerationException If there is an error during image generation.
     */
    private List<ImageMetaData> executeRequest(ImageDtoIn requestBody) throws ImageGenerationException {
        try {
            validateImageDto(requestBody);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(endpointUrl))
                    .header("Content-Type", APPLICATION_JSON)
                    .header("Authorization", "Bearer " + apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(Constants.GSON.toJson(requestBody)))
                    .timeout(REQUEST_TIMEOUT)
                    .build();

            long startMs = System.currentTimeMillis();
            HttpResponse<String> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
            long elapsedMs = System.currentTimeMillis() - startMs;
            if (response.statusCode() == 200) {
                LOGGER.info("OpenAI image API responded in {}ms (status 200)", elapsedMs);
                return getImageGenerationResponse(response.body());
            }
            LOGGER.error("Error in OpenAI API call, status code: {}, response body: {}",
                    response.statusCode(), response.body());
            throw new ImageGenerationException("OpenAI API returned status code: " + response.statusCode());
        } catch (IOException cause) {
            LOGGER.error("IO error during image generation: {}", cause.getMessage(), cause);
            throw new ImageGenerationException("Failed to generate image due to IO error", cause);
        } catch (InterruptedException cause) {
            Thread.currentThread().interrupt();
            LOGGER.error("Image generation was interrupted: {}", cause.getMessage(), cause);
            throw new ImageGenerationException("Image generation was interrupted", cause);
        }
    }

    /**
     * Validates the ImageDtoIn object to ensure it has valid parameters.
     *
     * @param imageDtoIn The ImageDtoIn object to validate.
     */
    private void validateImageDto(ImageDtoIn imageDtoIn) {
        Integer imageCount = imageDtoIn.getN();
        if (imageCount != null && (imageCount < 1 || imageCount > 10)) {
            throw new IllegalArgumentException("imageCount must be between 1 and 10");
        }
        if (!model.equals(GPT_IMAGE_2)) {
            throw new IllegalArgumentException("model must be " + GPT_IMAGE_2);
        }
        String quality = imageDtoIn.getQuality();
        if (!"low".equals(quality) && !"medium".equals(quality)
                && !"high".equals(quality) && !"auto".equals(quality)) {
            throw new IllegalArgumentException("quality must be low, medium, high, or auto");
        }
        String size = imageDtoIn.getSize();
        if (!size.equals("1024x1024") && !size.equals("1024x1536") && !size.equals("1536x1024")) {
            throw new IllegalArgumentException("size must be 1024x1024, 1024x1536, or 1536x1024");
        }
    }

    /**
     * Parses the response body to extract image generation metadata.
     *
     * @param responseBody The response body from the API call
     * @return A list of ImageMetaData containing the generated image details
     * @throws IOException If there is an error parsing the response body
     */
    private List<ImageMetaData> getImageGenerationResponse(String responseBody) throws IOException {
        if (responseBody == null) {
            LOGGER.error("Empty response body from OpenAI image API");
            return Collections.emptyList();
        }
        ImageGenerationResponse image = Constants.GSON.fromJson(responseBody, ImageGenerationResponse.class);
        if (image == null) {
            throw new IOException("Could not parse OpenAI image response");
        }
        if (image.getData() == null || image.getData().isEmpty()) {
            throw new IOException("Got no response choice from OpenAI image API");
        }
        if (image.getData().size() > 1) {
            LOGGER.info("We received > 1 choice but only replying with the first");
        }
        return image.getData();
    }

    /**
     * Generates an icon image and saves it to the file repository.
     * Creates an image from the prompt, resizes it to 256x256, and stores it.
     *
     * <p>Handles both response shapes the OpenAI image API can emit: an inline base64 payload
     * ({@code b64_json}, used by gpt-image-* models) or a CDN URL ({@code url}, used by
     * DALL-E models and gpt-image-* when {@code response_format=url}).</p>
     *
     * @param prompt         The prompt to use for generating the image
     * @param fileRepository The file repository to store the generated image
     * @return The media ID of the generated image, or {@code null} if generation fails
     * @throws ImageStorageException If there is an error during image storage
     */
    public String generateIcon(String prompt, FileRepository fileRepository) throws ImageStorageException {
        ImageMetaData imageData = generate(prompt);
        if (imageData == null) {
            return null;
        }
        try {
            File file = extractImage(imageData);
            if (file == null) {
                LOGGER.error("Image response item contained neither b64_json nor url");
                return null;
            }
            try (final FileHandle fileHandle = fileRepository.createNewFileByName(file.getName())) {
                fileHandle.setContent(new FileInputStream(file));
                return fileHandle.getFile().getMediaId();
            }
        } catch (IOException cause) {
            LOGGER.error("Failed to store generated image: {}", cause.getMessage(), cause);
            throw new ImageStorageException("Failed to store generated image", cause);
        }
    }

    /**
     * Materialises the image payload — base64 inline data or a CDN URL — into a resized
     * 256x256 PNG on disk. Returns {@code null} if the payload carries neither field.
     *
     * @param imageData a single image item from the API response
     * @return a temporary PNG file with the resized image, or {@code null} if the item is empty
     * @throws IOException if decoding, downloading, or writing fails
     */
    private File extractImage(ImageMetaData imageData) throws IOException {
        BufferedImage originalImage;
        String b64 = imageData.getB64Json();
        String urlString = imageData.getUrl();
        if (b64 != null && !b64.isEmpty()) {
            byte[] bytes = java.util.Base64.getDecoder().decode(b64);
            originalImage = ImageIO.read(new java.io.ByteArrayInputStream(bytes));
        } else if (urlString != null && !urlString.isEmpty()) {
            originalImage = ImageIO.read(URI.create(urlString).toURL());
        } else {
            return null;
        }
        if (originalImage == null) {
            throw new IOException("Decoded/downloaded image bytes were not a valid image");
        }
        File targetFile = new File(String.format("%s/%s.png",
                System.getProperty("java.io.tmpdir"), UUID.randomUUID()));
        BufferedImage resizedImage = new BufferedImage(256, 256, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2d = resizedImage.createGraphics();
        g2d.drawImage(originalImage.getScaledInstance(256, 256, Image.SCALE_SMOOTH),
                0, 0, 256, 256, null);
        g2d.dispose();
        ImageIO.write(resizedImage, "png", targetFile);
        return targetFile;
    }
}
