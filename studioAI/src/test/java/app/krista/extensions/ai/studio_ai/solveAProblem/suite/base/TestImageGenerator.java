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

package app.krista.extensions.ai.studio_ai.solveAProblem.suite.base;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

/**
 * Generates real image bytes programmatically for file processing tests.
 * Produces valid PNG/JPEG with correct magic bytes so MIME detection works.
 */
public final class TestImageGenerator {

    private TestImageGenerator() {
    }

    /**
     * Creates valid PNG image bytes.
     *
     * @param width  image width in pixels
     * @param height image height in pixels
     * @return byte array containing a valid PNG image
     */
    public static byte[] createPngBytes(int width, int height) {

        try {
            BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(image, "png", baos);
            return baos.toByteArray();
        } catch (IOException e) {
            throw new RuntimeException("Failed to generate PNG test image", e);
        }
    }

    /**
     * Creates valid JPEG image bytes.
     *
     * @param width  image width in pixels
     * @param height image height in pixels
     * @return byte array containing a valid JPEG image
     */
    public static byte[] createJpegBytes(int width, int height) {

        try {
            BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(image, "jpg", baos);
            return baos.toByteArray();
        } catch (IOException e) {
            throw new RuntimeException("Failed to generate JPEG test image", e);
        }
    }

    /**
     * Creates non-image bytes (plain text content).
     * Used for unsupported file type tests — MIME detection will return "unknown".
     */
    public static byte[] createTextFileBytes() {

        return "This is a plain text file, not an image.".getBytes();
    }
}
