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

package app.krista.extensions.ai.studio_ai.solveAProblem;

import app.krista.extensions.ai.studio_ai.utils.ImageProcessor;
import app.krista.ksdk.files.FileHandle;
import app.krista.ksdk.files.FileRepository;
import app.krista.model.base.File;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.Map;

import static app.krista.extensions.ai.studio_ai.constants.Constants.OPENAI;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.when;

@Disabled
class ImageProcessorTest {

    @Mock
    private FileRepository fileRepository;

    @Mock
    private FileHandle fileHandle;

    private ImageProcessor processor;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        processor = new ImageProcessor(fileRepository, OPENAI);
    }

    @Test
    void testProcessFiles_ValidImage() throws Exception {
        BufferedImage image = new BufferedImage(100, 100, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(image, "png", baos);
        byte[] imageBytes = baos.toByteArray();

        File file = new File(imageBytes.length, "test.png", "png", "123");
        when(fileRepository.getFile(any())).thenReturn(fileHandle);
        when(fileHandle.getContent()).thenReturn(new ByteArrayInputStream(imageBytes));

        List<String> result = processor.processFiles(
                List.of(Map.of("fileName", "test.png", "extension", "png", "mediaId", "123", "length", imageBytes.length)),
                "path"
        );

        assertFalse(result.isEmpty(), "Result should contain the processed file name");
        assertEquals(List.of("test.png"), result, "Result should include test.png");
        assertFalse(processor.getIgnoredFileMap().containsKey("test.png"), "Valid file should not be ignored");
        assertEquals(1, processor.getBase64FileMap().size(), "Base64 file map should contain one entry");
    }

    @Test
    void testProcessFiles_UnsupportedType() throws Exception {
        File file = new File(1000, "test.txt", "txt", "123");
        when(fileRepository.getFile(any())).thenReturn(fileHandle);
        when(fileHandle.getContent()).thenReturn(new ByteArrayInputStream(new byte[]{0x00}));

        List<String> result = processor.processFiles(
                List.of(Map.of("fileName", "test.txt", "extension", "txt", "mediaId", "123", "length", 1000)),
                "path"
        );
        Map<String, String> ignoredFileMap = processor.getIgnoredFileMap();

        assertFalse(ignoredFileMap.isEmpty(), "Result should be empty for unsupported file type");
        assertEquals("Unsupported file type: txt", ignoredFileMap.get("test.txt"), "File should be ignored with correct reason");
    }

    @Test
    void testProcessFiles_TooLarge() throws Exception {
        File file = new File(6_000_000, "test.png", "png", "123");
        when(fileRepository.getFile(any())).thenReturn(fileHandle);
        when(fileHandle.getContent()).thenReturn(new ByteArrayInputStream(new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47}));

        List<String> result = processor.processFiles(
                List.of(Map.of("fileName", "test.png", "extension", "png", "mediaId", "123", "length", 6_000_000)),
                "path"
        );
        assertEquals("File size exceeds 5MB", processor.getIgnoredFileMap().get("test.png"), "File should be ignored with correct reason");
    }

    @Test
    void testProcessCamera_MissingMediaId() {
        String result = processor.processCamera(
                Map.of("fileName", "test.jpg", "extension", "jpg", "length", 1000),
                "path"
        );

        assertNull(result, "Result should be null for missing mediaId");
        assertEquals("Missing mediaId", processor.getIgnoredFileMap().get("test.jpg"), "File should be ignored with correct reason");
    }

    @Test
    void testProcessFiles_ImageNeedsResizing() throws Exception {
        BufferedImage largeImage = new BufferedImage(2000, 2000, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(largeImage, "png", baos);
        byte[] imageBytes = baos.toByteArray();

        File file = new File(imageBytes.length, "large.png", "png", "123");
        when(fileRepository.getFile(any())).thenReturn(fileHandle);
        when(fileHandle.getContent()).thenReturn(new ByteArrayInputStream(imageBytes));

        List<String> result = processor.processFiles(
                List.of(Map.of("fileName", "large.png", "extension", "png", "mediaId", "123", "length", imageBytes.length)),
                "path"
        );

        assertFalse(result.isEmpty(), "Result should contain the processed file name");
        assertEquals(List.of("large.png"), result, "Result should include large.png");
        assertFalse(processor.getIgnoredFileMap().containsKey("large.png"), "Valid file should not be ignored");
        assertEquals(1, processor.getBase64FileMap().size(), "Base64 file map should contain one entry");
    }

    @Test
    void testProcessFiles_ValidJpegImage() throws Exception {
        BufferedImage image = new BufferedImage(100, 100, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(image, "jpg", baos);
        byte[] imageBytes = baos.toByteArray();

        File file = new File(imageBytes.length, "test.jpg", "jpg", "123");
        when(fileRepository.getFile(any())).thenReturn(fileHandle);
        when(fileHandle.getContent()).thenReturn(new ByteArrayInputStream(imageBytes));

        List<String> result = processor.processFiles(
                List.of(Map.of("fileName", "test.jpg", "extension", "jpg", "mediaId", "123", "length", imageBytes.length)),
                "path"
        );

        assertFalse(result.isEmpty(), "Result should contain the processed file name");
        assertEquals(List.of("test.jpg"), result, "Result should include test.jpg");
        assertFalse(processor.getIgnoredFileMap().containsKey("test.jpg"), "Valid file should not be ignored");
        assertEquals(1, processor.getBase64FileMap().size(), "Base64 file map should contain one entry");
    }

    @Test
    void testProcessFiles_TokenLimitExceeded() throws Exception {
        BufferedImage image = new BufferedImage(100, 100, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(image, "png", baos);
        byte[] imageBytes = baos.toByteArray();

        File file = new File(imageBytes.length, "test.png", "png", "123");
        when(fileRepository.getFile(any())).thenReturn(fileHandle);
        when(fileHandle.getContent()).thenReturn(new ByteArrayInputStream(imageBytes));

        // Simulate high token count
        processor.setTotalTokens(100_000);
        List<String> result = processor.processFiles(
                List.of(Map.of("fileName", "test.png", "extension", "png", "mediaId", "123", "length", imageBytes.length)),
                "path"
        );


        assertEquals("File exceeds token limit", processor.getIgnoredFileMap().get("test.png"), "File should be ignored with correct reason");
    }
}