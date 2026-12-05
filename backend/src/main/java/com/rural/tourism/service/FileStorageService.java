package com.rural.tourism.service;

import com.rural.tourism.common.BusinessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * 本地文件存储服务：扩展名白名单 + 真实文件头魔数（Magic Number）校验 + UUID 防覆盖 + 路径穿越防护
 */
@Service
public class FileStorageService {

    private static final Logger log = LoggerFactory.getLogger(FileStorageService.class);
    private static final long MAX_FILE_SIZE = 5L * 1024 * 1024;
    private static final List<String> ALLOWED_EXTS = Arrays.asList(".jpg", ".jpeg", ".png", ".webp");

    private final Path uploadRoot;

    public FileStorageService(@Value("${app.security.upload-dir:}") String configuredUploadDir) {
        String baseDir = (configuredUploadDir != null && !configuredUploadDir.trim().isEmpty())
                ? configuredUploadDir.trim()
                : Paths.get(System.getProperty("user.dir"), "uploads").toString();
        this.uploadRoot = Paths.get(baseDir).toAbsolutePath().normalize();
    }

    public String uploadImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(400, "请选择要上传的图片文件");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new BusinessException(400, "单张图片不能超过 5MB");
        }

        String original = file.getOriginalFilename();
        String ext = extractExtension(original);
        if (!ALLOWED_EXTS.contains(ext)) {
            throw new BusinessException(400, "仅支持 jpg/jpeg/png/webp 格式图片");
        }

        byte[] header = readHeader(file);
        String detectedType = detectImageType(header);
        if (detectedType == null || !isExtensionMatchingType(ext, detectedType)) {
            log.warn("拦截伪造后缀或非法文件头上传: originalFilename={}, ext={}, detectedType={}",
                    original, ext, detectedType);
            throw new BusinessException(400, "文件内容与图片格式不匹配，请上传真实有效的图片");
        }

        try {
            Files.createDirectories(uploadRoot);
            String filename = UUID.randomUUID().toString().replace("-", "") + ext;
            Path targetPath = uploadRoot.resolve(filename).normalize();
            if (!targetPath.startsWith(uploadRoot)) {
                throw new BusinessException(400, "非法的文件保存路径");
            }
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, targetPath, StandardCopyOption.REPLACE_EXISTING);
            }
            return "/uploads/" + filename;
        } catch (IOException ex) {
            log.error("保存上传图片失败: originalFilename={}", original, ex);
            throw new BusinessException(500, "图片保存失败，请稍后重试");
        }
    }

    private String extractExtension(String filename) {
        if (filename == null) {
            return "";
        }
        int dot = filename.lastIndexOf('.');
        return dot >= 0 ? filename.substring(dot).toLowerCase() : "";
    }

    private byte[] readHeader(MultipartFile file) {
        byte[] buf = new byte[16];
        try (InputStream in = file.getInputStream()) {
            int offset = 0;
            while (offset < buf.length) {
                int read = in.read(buf, offset, buf.length - offset);
                if (read == -1) {
                    break;
                }
                offset += read;
            }
            return Arrays.copyOf(buf, offset);
        } catch (IOException ex) {
            throw new BusinessException(400, "无法读取上传文件内容");
        }
    }

    /**
     * 基于文件头魔数识别真实图片类型
     */
    public static String detectImageType(byte[] header) {
        if (header == null || header.length < 3) {
            return null;
        }
        // JPEG: FF D8 FF
        if ((header[0] & 0xFF) == 0xFF && (header[1] & 0xFF) == 0xD8 && (header[2] & 0xFF) == 0xFF) {
            return "jpeg";
        }
        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if (header.length >= 8
                && (header[0] & 0xFF) == 0x89
                && header[1] == 0x50 && header[2] == 0x4E && header[3] == 0x47
                && header[4] == 0x0D && header[5] == 0x0A && header[6] == 0x1A && header[7] == 0x0A) {
            return "png";
        }
        // WEBP: RIFF....WEBP
        if (header.length >= 12
                && header[0] == 'R' && header[1] == 'I' && header[2] == 'F' && header[3] == 'F'
                && header[8] == 'W' && header[9] == 'E' && header[10] == 'B' && header[11] == 'P') {
            return "webp";
        }
        return null;
    }

    private boolean isExtensionMatchingType(String ext, String detectedType) {
        if ("jpeg".equals(detectedType)) {
            return ".jpg".equals(ext) || ".jpeg".equals(ext);
        }
        if ("png".equals(detectedType)) {
            return ".png".equals(ext);
        }
        if ("webp".equals(detectedType)) {
            return ".webp".equals(ext);
        }
        return false;
    }
}
