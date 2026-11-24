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

package app.krista.extensions.ai.studio_ai.solveAProblem.suite.unit;

import app.krista.extension.executor.ExtensionResponse;
import app.krista.extensions.ai.studio_ai.solveAProblem.suite.base.BaseSolveAProblemTest;
import app.krista.extensions.ai.studio_ai.solveAProblem.suite.base.TestDataBuilder;
import app.krista.extensions.ai.studio_ai.solveAProblem.suite.base.TestImageGenerator;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;


/**
 * Tests for file/image processing: valid images, unsupported types, missing mediaId, max limit.
 */
@Tag("solve-a-problem")
class FileProcessingTest extends BaseSolveAProblemTest {

    private String buildFileInput(String name, String fileName, String extension, String mediaId, int length) {

        Map<String, Object> fileMap = new LinkedHashMap<>();
        fileMap.put("fileName", fileName);
        fileMap.put("extension", extension);
        fileMap.put("mediaId", mediaId);
        fileMap.put("length", length);
        return TestDataBuilder.inputVariable(name, "File", List.of(fileMap));
    }

    @Test
    void validPngImage() {

        if (!isMockMode()) return;
        byte[] pngBytes = TestImageGenerator.createPngBytes(10, 10);
        mockFileWithImage(pngBytes);

        String input = TestDataBuilder.wrapArray(buildFileInput("photo", "test.png", "png", "123", pngBytes.length));
        String expected = TestDataBuilder.wrapArray(TestDataBuilder.expectedOutput("result", "Text"));
        String mockResponse = TestDataBuilder.mockLlmResponse(
                List.of(TestDataBuilder.directOutput("result", "Text", "Image analyzed.")),
                90, "Done.");
        mockLlmImageResponse(mockResponse);

        ExtensionResponse response = solve("Describe image", input, expected);
        assertSuccess(response);

        if (isMockMode()) {
            verifyImageApiCalled();
        }
    }

    @Test
    void validJpegImage() {

        if (!isMockMode()) return;
        byte[] jpegBytes = TestImageGenerator.createJpegBytes(10, 10);
        mockFileWithImage(jpegBytes);

        String input = TestDataBuilder.wrapArray(buildFileInput("photo", "test.jpg", "jpg", "456", jpegBytes.length));
        String expected = TestDataBuilder.wrapArray(TestDataBuilder.expectedOutput("result", "Text"));
        mockLlmImageResponse(TestDataBuilder.mockLlmResponse(
                List.of(TestDataBuilder.directOutput("result", "Text", "JPEG analyzed.")),
                90, "Done."));

        ExtensionResponse response = solve("Describe image", input, expected);
        assertSuccess(response);
    }

    /**
     * When the only file provided is unsupported (e.g. .txt), no image is available,
     * so the request should be routed to the text API rather than the image API.
     */
    @Test
    void unsupportedFileType() {

        if (!isMockMode()) return;
        byte[] textBytes = TestImageGenerator.createTextFileBytes();
        mockFileWithImage(textBytes);

        String input = TestDataBuilder.wrapArray(buildFileInput("doc", "notes.txt", "txt", "789", textBytes.length));
        String expected = TestDataBuilder.wrapArray(TestDataBuilder.expectedOutput("result", "Text"));

        // Mock both APIs so we can assert which one is actually called
        mockLlmTextResponse(TestDataBuilder.mockLlmResponse(
                List.of(TestDataBuilder.directOutput("result", "Text", "File was ignored.")),
                60, "Text path"));
        mockLlmImageResponse(TestDataBuilder.mockLlmResponse(
                List.of(TestDataBuilder.directOutput("result", "Text", "File was ignored.")),
                60, "Image path"));

        solve("Process file <variable>doc</variable>", input, expected);

        verifyTextApiCalled();
        verifyImageApiNotCalled();
    }

    /**
     * A file entry with no mediaId cannot be loaded as an image, so the request
     * should still complete successfully without crashing.
     */
    @Test
    void missingMediaId() {

        if (!isMockMode()) return;
        String input = TestDataBuilder.wrapArray(buildFileInput("photo", "test.png", "png", null, 1000));
        String expected = TestDataBuilder.wrapArray(TestDataBuilder.expectedOutput("result", "Text"));
        mockLlmImageResponse(TestDataBuilder.mockLlmResponse(
                List.of(TestDataBuilder.directOutput("result", "Text", "Missing.")),
                50, "Ignored."));

        ExtensionResponse response = solve("Describe", input, expected);
        assertSuccess(response);
    }

    @Test
    void maxImagesLimitExceeded() {

        if (!isMockMode()) return;
        byte[] pngBytes = TestImageGenerator.createPngBytes(10, 10);
        mockFileWithMultipleImages(pngBytes, 15);

        // Build 11 file inputs — only first 10 should be accepted
        List<Map<String, Object>> files = new ArrayList<>();
        for (int i = 0; i < 11; i++) {
            Map<String, Object> fileMap = new LinkedHashMap<>();
            fileMap.put("fileName", "img" + i + ".png");
            fileMap.put("extension", "png");
            fileMap.put("mediaId", "id" + i);
            fileMap.put("length", pngBytes.length);
            files.add(fileMap);
        }
        String input = TestDataBuilder.wrapArray(TestDataBuilder.inputVariable("photos", "File", files));
        String expected = TestDataBuilder.wrapArray(TestDataBuilder.expectedOutput("result", "Text"));
        mockLlmImageResponse(TestDataBuilder.mockLlmResponse(
                List.of(TestDataBuilder.directOutput("result", "Text", "Processed 10.")),
                80, "11th ignored."));

        ExtensionResponse response = solve("Describe images", input, expected);
        assertSuccess(response);
    }
}
