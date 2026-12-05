package com.rural.tourism.service;

import com.rural.tourism.common.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class FileStorageServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void uploadImage_validPngAndJpegAndWebp_succeeds() {
        FileStorageService service = new FileStorageService(tempDir.toString());

        byte[] pngBytes = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00};
        MockMultipartFile pngFile = new MockMultipartFile("file", "spot.png", "image/png", pngBytes);
        String pngUrl = service.uploadImage(pngFile);
        assertTrue(pngUrl.startsWith("/uploads/") && pngUrl.endsWith(".png"));
        assertTrue(Files.exists(tempDir.resolve(pngUrl.substring("/uploads/".length()))));

        byte[] jpgBytes = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10};
        MockMultipartFile jpgFile = new MockMultipartFile("file", "banner.jpg", "image/jpeg", jpgBytes);
        String jpgUrl = service.uploadImage(jpgFile);
        assertTrue(jpgUrl.startsWith("/uploads/") && jpgUrl.endsWith(".jpg"));

        byte[] webpBytes = new byte[]{'R', 'I', 'F', 'F', 0x24, 0x00, 0x00, 0x00, 'W', 'E', 'B', 'P', 0x56};
        MockMultipartFile webpFile = new MockMultipartFile("file", "photo.webp", "image/webp", webpBytes);
        String webpUrl = service.uploadImage(webpFile);
        assertTrue(webpUrl.startsWith("/uploads/") && webpUrl.endsWith(".webp"));
    }

    @Test
    void uploadImage_spoofedScriptAsJpg_rejectedByMagicNumber() {
        FileStorageService service = new FileStorageService(tempDir.toString());
        byte[] fakeBytes = "<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile fakeJpg = new MockMultipartFile("file", "evil.jpg", "image/jpeg", fakeBytes);

        BusinessException ex = assertThrows(BusinessException.class, () -> service.uploadImage(fakeJpg));
        assertEquals(400, ex.getCode());
        assertTrue(ex.getMessage().contains("不匹配"));
    }

    @Test
    void uploadImage_pngHeaderWithJpgSuffix_rejected() {
        FileStorageService service = new FileStorageService(tempDir.toString());
        byte[] pngBytes = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
        MockMultipartFile mismatched = new MockMultipartFile("file", "fake.jpg", "image/jpeg", pngBytes);

        BusinessException ex = assertThrows(BusinessException.class, () -> service.uploadImage(mismatched));
        assertEquals(400, ex.getCode());
    }

    @Test
    void uploadImage_emptyOrDisallowedExt_rejected() {
        FileStorageService service = new FileStorageService(tempDir.toString());
        MockMultipartFile empty = new MockMultipartFile("file", "empty.png", "image/png", new byte[0]);
        assertThrows(BusinessException.class, () -> service.uploadImage(empty));

        MockMultipartFile svg = new MockMultipartFile("file", "icon.svg", "image/svg+xml",
                "<svg></svg>".getBytes(StandardCharsets.UTF_8));
        assertThrows(BusinessException.class, () -> service.uploadImage(svg));
    }
}
