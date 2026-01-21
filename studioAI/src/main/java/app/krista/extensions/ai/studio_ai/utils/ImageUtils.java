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

import java.util.Base64;

/**
 * Utility class for image processing operations.
 * Provides common functionality for Base64 encoding/decoding and MIME type detection.
 */
public class ImageUtils {

    private ImageUtils() {
        // Private constructor to prevent instantiation
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }

    /**
     * Strips the Base64 prefix (e.g., "data:image/png;base64,") from a Base64-encoded string.
     * If no prefix is found, returns the original string.
     *
     * @param base64WithPrefix the Base64 string that may contain a prefix
     * @return the Base64 string without the prefix, or null if input is null
     */
    public static String stripBase64Prefix(String base64WithPrefix) {
        if (base64WithPrefix == null) {
            return null;
        }
        int base64StartIndex = base64WithPrefix.indexOf("base64,");
        if (base64StartIndex != -1) {
            return base64WithPrefix.substring(base64StartIndex + 7);
        }
        return base64WithPrefix;
    }

    /**
     * Detects the MIME type of an image from a Base64-encoded string.
     * Decodes the Base64 string and analyzes the file signature (magic bytes).
     *
     * @param base64 the Base64-encoded image string (with or without prefix)
     * @return the detected MIME type (e.g., "image/png", "image/jpeg"), or null if detection fails
     */
    public static String detectMimeType(String base64) {
        if (base64 == null) {
            return null;
        }
        try {
            // Strip prefix if present
            String cleanBase64 = stripBase64Prefix(base64);
            byte[] bytes = Base64.getDecoder().decode(cleanBase64);
            return detectMimeType(bytes);
        } catch (IllegalArgumentException e) {
            // Invalid Base64 string
            return null;
        }
    }

    /**
     * Detects the MIME type of an image from its byte array.
     * Analyzes the file signature (magic bytes) to determine the image format.
     * <p>
     * Supported formats:
     * - PNG: 89 50 4E 47
     * - JPEG: FF D8
     * - GIF: 47 49 46
     * - WebP: "WEBP" at bytes 8-11
     *
     * @param bytes the byte array of the image
     * @return the detected MIME type (e.g., "image/png", "image/jpeg"), or "image/jpeg" as default fallback
     */
    public static String detectMimeType(byte[] bytes) {
        if (bytes == null || bytes.length < 4) {
            return "image/jpeg"; // default fallback
        }

        // PNG: 89 50 4E 47
        if ((bytes[0] & 0xFF) == 0x89 && (bytes[1] & 0xFF) == 0x50 &&
                (bytes[2] & 0xFF) == 0x4E && (bytes[3] & 0xFF) == 0x47) {
            return "image/png";
        }

        // JPEG: FF D8
        if ((bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8) {
            return "image/jpeg";
        }

        // GIF: 47 49 46
        if ((bytes[0] & 0xFF) == 0x47 && (bytes[1] & 0xFF) == 0x49 &&
                (bytes[2] & 0xFF) == 0x46) {
            return "image/gif";
        }

        // WebP: Check for "WEBP" at bytes 8-11
        if (bytes.length >= 12) {
            if ((bytes[8] & 0xFF) == 0x57 && (bytes[9] & 0xFF) == 0x45 &&
                    (bytes[10] & 0xFF) == 0x42 && (bytes[11] & 0xFF) == 0x50) {
                return "image/webp";
            }
        }

        return "image/jpeg"; // default fallback
    }
}

