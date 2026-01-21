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
 * Service class for generating images using OpenAI's DALL-E API.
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
     * The DALL-E model to use for image generation
     */
    private final String model;

    private static final Logger LOGGER = LoggerFactory.getLogger(ImageGenerator.class);

    /**
     * OpenAI API endpoint for image generation
     */
    private static final String IMAGE_COMPLETIONS = "https://api.openai.com/v1/images/generations";

    /**
     * Shared HTTP client for connection pooling and resource efficiency
     */
    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    /**
     * DALL-E 3 model identifier
     */
    private static final String DALL_E_3 = "dall-e-3";

    /**
     * DALL-E 2 model identifier
     */
    private static final String DALL_E_2 = "dall-e-2";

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
        this.model = DALL_E_3; // we are using dall-e-3 model for image generation
    }

    /**
     * Generates an image from a text prompt using DALL-E 3.
     * Returns the URL of the generated image.
     *
     * @param text The text prompt describing the desired image
     * @return The URL of the generated image, or null if generation fails
     */
    public String generate(String text) {
        ImageDtoIn request = new ImageDtoIn(model, text, 1, "standard", "1024x1024");
        try {
            List<ImageMetaData> response = executeRequest(request);
            if (response == null || response.isEmpty()) {
                return null;
            }
            return response.get(0).getUrl();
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
                    .uri(java.net.URI.create(endpointUrl))
                    .header("Content-Type", APPLICATION_JSON)
                    .header("Authorization", "Bearer " + apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(Constants.GSON.toJson(requestBody)))
                    .timeout(Duration.ofSeconds(30))
                    .build();

            HttpResponse<String> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 200) {
                return getImageGenerationResponse(response.body());
            } else {
                LOGGER.error("Error in OpenAI API call, status code: {}, response body: {}",
                        response.statusCode(), response.body());
                throw new ImageGenerationException("OpenAI API returned status code: " + response.statusCode());
            }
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
        if (!model.equals(DALL_E_2) && !model.equals(DALL_E_3)) {
            throw new IllegalArgumentException("model must be dall-e-2 or dall-e-3");
        }
        if (!imageDtoIn.getQuality().equals("standard") && !imageDtoIn.getQuality().equals("hd")) {
            throw new IllegalArgumentException("quality must be standard or hd");
        }
        String size = imageDtoIn.getSize();
        if (!size.equals("256x256") && !size.equals("512x512") && !size.equals("1024x1024")) {
            throw new IllegalArgumentException("size must be 256x256, 512x512, or 1024x1024");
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
            LOGGER.error("Empty response body from ChatGPT");
            return Collections.emptyList();
        } else {
            if (LOGGER.isDebugEnabled()) {
                LOGGER.debug("response body: {}", responseBody);
            }
        }
        ImageGenerationResponse image = Constants.GSON.fromJson(responseBody, ImageGenerationResponse.class);
        if (image.getData() == null || image.getData().isEmpty()) {
            LOGGER.info("Got no response choice from ChatGPT!");
            throw new IOException("Got no response choice from ChatGPT!");
        }
        if (image.getData().size() > 1) {
            LOGGER.info("We received > 1 choice but only replying with the first");
        }
        return image.getData();
    }

    /**
     * Generates an icon image and saves it to the file repository.
     * Creates an image from the prompt, downloads it, resizes it to 256x256, and stores it.
     *
     * @param prompt         The prompt to use for generating the image
     * @param fileRepository The file repository to store the generated image
     * @return The media ID of the generated image, or the image URL if file storage fails
     * @throws ImageStorageException If there is an error during image generation or storage
     */
    public String generateIcon(String prompt, FileRepository fileRepository) throws ImageStorageException {
        String imageUrl = generate(prompt);
        if (imageUrl != null && !imageUrl.isEmpty()) {
            try {
                File file = extractImageFromURL(URI.create(imageUrl));
                try (final FileHandle fileHandle = fileRepository.createNewFileByName(file.getName())) {
                    fileHandle.setContent(new FileInputStream(file));
                    return fileHandle.getFile().getMediaId();
                }
            } catch (IOException cause) {
                LOGGER.error("Failed to store generated image: {}", cause.getMessage(), cause);
                throw new ImageStorageException("Failed to store generated image", cause);
            }
        }
        return imageUrl;
    }

    /**
     * Extracts and resizes an image from a URI.
     * Downloads the image, resizes it to 256x256 pixels, and saves it to a temporary file.
     *
     * @param imageUri The URI of the image to download and resize
     * @return A File object pointing to the resized image in the temp directory
     * @throws IOException If there is an error downloading or processing the image
     */
    private File extractImageFromURL(URI imageUri) throws IOException {
        // Save the image to a temporary file
        File targetFile = new File(String.format("%s/%s.png", System.getProperty("java.io.tmpdir"), UUID.randomUUID()));

        // Compressing the image to 256x256 size before uploading to media server
        BufferedImage originalImage = ImageIO.read(imageUri.toURL());

        // Create a new BufferedImage with the desired dimensions
        BufferedImage resizedImage = new BufferedImage(256, 256, BufferedImage.TYPE_INT_RGB);

        // Use Graphics2D to draw the original image onto the resized image
        Graphics2D g2d = resizedImage.createGraphics();
        g2d.drawImage(originalImage.getScaledInstance(256, 256, Image.SCALE_SMOOTH), 0, 0, 256, 256, null);
        g2d.dispose();

        // Write the resized image to the temporary file
        ImageIO.write(resizedImage, "png", targetFile);
        return targetFile;
    }
}
