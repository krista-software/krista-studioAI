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

/**
 * Custom exception for image generation errors.
 * Thrown when there are issues during the image generation process.
 */
public class ImageGenerationException extends Exception {

    /**
     * Constructs a new ImageGenerationException with the specified detail message.
     *
     * @param message The detail message
     */
    public ImageGenerationException(String message) {
        super(message);
    }

    /**
     * Constructs a new ImageGenerationException with the specified detail message and cause.
     *
     * @param message The detail message
     * @param cause   The cause of the exception
     */
    public ImageGenerationException(String message, Throwable cause) {
        super(message, cause);
    }
}

