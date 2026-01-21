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

package app.krista.extensions.ai.studio_ai.utils;

import app.krista.ksdk.files.FileHandle;
import app.krista.ksdk.files.FileRepository;
import app.krista.model.base.File;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.*;
import java.util.List;

import static app.krista.extensions.ai.studio_ai.constants.Constants.OPENAI;

/**
 * Handles image processing, including validation, resizing, Base64 encoding, and token calculation.
 */
public class ImageProcessor {

    private static final Logger LOGGER = LoggerFactory.getLogger(ImageProcessor.class);
    private static final Set<String> ALLOWED_IMAGE_MIME_TYPES = Set.of("image/jpeg", "image/png", "image/webp", "image/gif");
    private static final long MAX_IMAGE_SIZE_BYTES = 5 * 1024 * 1024; // 5MB
    private static final int RECOMMENDED_MAX_DIMENSION = 1568;
    private static final long MAX_PIXEL_COUNT = 1_150_000; // 1.15 megapixels
    private static final int MAX_MAP_SIZE = 10; // Image limit

    // OpenAI GPT-4 Vision token calculation constants
    private static final int OPENAI_TILE_SIZE = 512;
    private static final int OPENAI_TOKENS_PER_TILE = 170;
    private static final int OPENAI_BASE_TOKENS = 85;

    // Claude image token calculation constant
    private static final int CLAUDE_PIXELS_PER_TOKEN = 750;

    private long totalTokens = 0;
    private final List<Map<String, String>> base64FileMap = new ArrayList<>();
    private final Map<String, String> ignoredFileMap = new HashMap<>();
    private final FileRepository fileRepository;
    private final long maxTotalTokens;
    private final String llmType;

    /**
     * Creates an ImageProcessor with model-specific token limit and token calculation.
     *
     * @param fileRepository the file repository for accessing files
     * @param llmType        the LLM type (OPENAI or CLAUDE) to determine token limits and calculation method
     */
    public ImageProcessor(FileRepository fileRepository, String llmType) {
        this.fileRepository = fileRepository;
        this.llmType = llmType;
        this.maxTotalTokens = TokenCounter.getContextLimit(llmType);
    }

    /**
     * Returns a read-only view of the Base64 file map.
     */
    public List<Map<String, String>> getBase64FileMap() {
        return Collections.unmodifiableList(base64FileMap);
    }

    /**
     * Returns a read-only view of the ignored file map.
     */
    public Map<String, String> getIgnoredFileMap() {
        return Collections.unmodifiableMap(ignoredFileMap);
    }

    public void setTotalTokens(long totalTextTokens) {
        this.totalTokens = totalTextTokens;
    }

    /**
     * Processes a list of file inputs, validating tokens (image + text).
     *
     * @param value List of file maps.
     * @param path  Path prefix for file names.
     * @return List of accepted file names.
     */
    public List<String> processFiles(Object value, String path) {
        if (!(value instanceof List<?> list)) {
            LOGGER.warn("Invalid file input: expected List, got {}", value);
            return new ArrayList<>();
        }
        List<String> acceptedFileNames = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof Map<?, ?> map) {
                String fileName = processFileInput(map, path);
                if (fileName != null) {
                    acceptedFileNames.add(fileName);
                }
            }
        }
        return acceptedFileNames;
    }

    /**
     * Processes a single camera file input.
     *
     * @param value Camera file map.
     * @param path  Path prefix for file name.
     * @return File name if processed, null otherwise.
     */
    public String processCamera(Object value, String path) {
        if (!(value instanceof Map<?, ?> map)) {
            LOGGER.warn("Invalid camera input: expected Map, got {}", value);
            return null;
        }
        return processFileInput(map, path);
    }

    private String processFileInput(Map<?, ?> map, String path) {
        try {
            String fileNameKey = map.containsKey("filename") ? "filename" : "fileName";
            String fileName = String.valueOf(map.get(fileNameKey));
            String extension = String.valueOf(map.get("extension"));
            String mediaId = String.valueOf(map.get("mediaId"));
            long length = map.get("length") instanceof Number n ? n.longValue() : 0;

            if (mediaId == null || mediaId.equals("null") || mediaId.isBlank()) {
                LOGGER.warn("Missing mediaId for file: {}", fileName);
                ignoredFileMap.put(fileName, "Missing mediaId");
                return null;
            }
            if (base64FileMap.size() >= MAX_MAP_SIZE) {
                LOGGER.error("Max images limit reached: {}", MAX_MAP_SIZE);
                ignoredFileMap.put(fileName, "Max images limit reached");
                return null;
            }

            File fileObj = new File(length, fileName, extension, mediaId);
            handleFile(fileObj, path);
            return fileName;
        } catch (Exception e) {
            String fileName = String.valueOf(map.get("fileName"));
            LOGGER.warn("Failed to parse file input for file: {}, {}", fileName, e.getMessage());
            ignoredFileMap.put(fileName, "Error parsing file: " + e.getMessage());
            return null;
        }
    }

    private void handleFile(File file, String path) {
        String fileName = file.getFileName() != null ? file.getFileName() : "unknown_file";

        // Validate file size
        if (file.getLength() > MAX_IMAGE_SIZE_BYTES) {
            LOGGER.error("File size exceeds 5MB for file: {}", fileName);
            ignoredFileMap.put(fileName, "File size exceeds 5MB");
            return;
        }

        try (FileHandle fileHandle = fileRepository.getFile(file);
             InputStream content = fileHandle.getContent()) {
            if (content == null) {
                LOGGER.error("File content is null for file: {}", fileName);
                ignoredFileMap.put(fileName, "File content is null");
                return;
            }

            byte[] fileBytes = content.readAllBytes();
            if (fileBytes.length > MAX_IMAGE_SIZE_BYTES) {
                LOGGER.error("Actual file size exceeds 5MB for file: {}", fileName);
                ignoredFileMap.put(fileName, "Actual file size exceeds 5MB");
                return;
            }

            String mimeType = detectMimeType(fileBytes);
            if (!ALLOWED_IMAGE_MIME_TYPES.contains(mimeType)) {
                LOGGER.error("Unsupported file type: {} for file: {}", file.getExtension(), fileName);
                ignoredFileMap.put(fileName, "Unsupported file type: " + file.getExtension());
                return;
            }

            BufferedImage image = ImageIO.read(new ByteArrayInputStream(fileBytes));
            if (image == null) {
                LOGGER.error("Image cannot be read for file: {}", fileName);
                ignoredFileMap.put(fileName, "Invalid image format");
                return;
            }

            int width = image.getWidth();
            int height = image.getHeight();

            boolean needsResize = width > RECOMMENDED_MAX_DIMENSION || height > RECOMMENDED_MAX_DIMENSION || (long) width * height > MAX_PIXEL_COUNT;
            long imageTokens = calculateImageTokens(width, height);
            if (needsResize) {
                LOGGER.info("Resizing image for file: {} (original: {}x{}, ~{} tokens)", fileName, width, height, imageTokens);
                image = resizeImage(image);
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                ImageIO.write(image, getFormatName(mimeType), baos);
                fileBytes = baos.toByteArray();
                imageTokens = calculateImageTokens(image.getWidth(), image.getHeight());
                LOGGER.info("Resized image for file: {} (new: {}x{}, ~{} tokens)", fileName, image.getWidth(), image.getHeight(), imageTokens);
            }

            if (fileBytes.length > MAX_IMAGE_SIZE_BYTES) {
                LOGGER.error("Resized image exceeds 5MB for file: {}", fileName);
                ignoredFileMap.put(fileName, "Resized image exceeds 5MB");
                return;
            }

            if (totalTokens + imageTokens > maxTotalTokens) {
                LOGGER.error("Total tokens exceed limit (current: {}, new image: {}, max: {}) for file: {}",
                        totalTokens, imageTokens, maxTotalTokens, fileName);
                ignoredFileMap.put(fileName, "File exceeds token limit");
                return;
            }

            String base64 = Base64.getEncoder().encodeToString(fileBytes);
            base64FileMap.add(Map.of(
                    "File Name", path + "-" + fileName,
                    "Base 64 Encoded Image String", base64
            ));
            totalTokens += imageTokens;
        } catch (IOException e) {
            LOGGER.error("I/O error while reading file: {}, {}", fileName, e.getMessage());
            ignoredFileMap.put(fileName, "I/O error: " + e.getMessage());
        } catch (Exception e) {
            LOGGER.error("Error processing file: {}, {}", fileName, e.getMessage());
            ignoredFileMap.put(fileName, "Error processing file: " + e.getMessage());
        }
    }

    /**
     * Calculates image tokens based on the LLM type.
     * <p>
     * OpenAI GPT-4 Vision: Uses 512x512 tiles, each tile = 170 tokens + 85 base tokens
     * Claude: Uses (width * height) / 750 formula
     *
     * @param width  image width in pixels
     * @param height image height in pixels
     * @return estimated token count for the image
     */
    private long calculateImageTokens(int width, int height) {
        if (OPENAI.equals(llmType)) {
            // OpenAI GPT-4 Vision: Calculate number of 512x512 tiles
            int tilesWidth = (int) Math.ceil((double) width / OPENAI_TILE_SIZE);
            int tilesHeight = (int) Math.ceil((double) height / OPENAI_TILE_SIZE);
            int totalTiles = tilesWidth * tilesHeight;

            // Each tile costs 170 tokens + 85 base tokens
            return ((long) totalTiles * OPENAI_TOKENS_PER_TILE + OPENAI_BASE_TOKENS);
        } else {
            // Claude: (width * height) / 750
            return (long) Math.ceil((double) (width * height) / CLAUDE_PIXELS_PER_TOKEN);
        }
    }

    private BufferedImage resizeImage(BufferedImage originalImage) {
        int width = originalImage.getWidth();
        int height = originalImage.getHeight();

        double dimensionScale = Math.min((double) RECOMMENDED_MAX_DIMENSION / width, (double) RECOMMENDED_MAX_DIMENSION / height);
        double pixelScale = Math.sqrt((double) MAX_PIXEL_COUNT / (width * height));
        double scale = Math.min(dimensionScale, pixelScale);
        int newWidth = Math.max(1, (int) (width * scale));
        int newHeight = Math.max(1, (int) (height * scale));

        Image scaledImage = originalImage.getScaledInstance(newWidth, newHeight, Image.SCALE_SMOOTH);
        BufferedImage resizedImage = new BufferedImage(newWidth, newHeight, originalImage.getType());
        Graphics2D g2d = resizedImage.createGraphics();
        g2d.drawImage(scaledImage, 0, 0, null);
        g2d.dispose();
        return resizedImage;
    }

    private String getFormatName(String mimeType) {
        return switch (mimeType) {
            case "image/png" -> "png";
            case "image/gif" -> "gif";
            case "image/webp" -> "webp";
            default -> "jpeg";
        };
    }

    private String detectMimeType(byte[] bytes) {
        if (bytes.length >= 12) {
            if ((bytes[0] & 0xFF) == 0x89 && (bytes[1] & 0xFF) == 0x50 &&
                    (bytes[2] & 0xFF) == 0x4E && (bytes[3] & 0xFF) == 0x47) {
                return "image/png";
            }
            if ((bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8) {
                return "image/jpeg";
            }
            if ((bytes[0] & 0xFF) == 0x47 && (bytes[1] & 0xFF) == 0x49 &&
                    (bytes[2] & 0xFF) == 0x46) {
                return "image/gif";
            }
            if ((bytes[8] & 0xFF) == 0x57 && (bytes[9] & 0xFF) == 0x45 &&
                    (bytes[10] & 0xFF) == 0x42 && (bytes[11] & 0xFF) == 0x50) {
                return "image/webp";
            }
        }
        return "unknown";
    }
}