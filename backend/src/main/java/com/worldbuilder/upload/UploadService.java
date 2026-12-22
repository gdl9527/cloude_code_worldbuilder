package com.worldbuilder.upload;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.worldbuilder.common.BadRequestException;
import com.worldbuilder.common.NotFoundException;
import com.worldbuilder.upload.UploadDtos.UploadDto;

@Service
@Transactional
public class UploadService {

    private final UploadMapper uploadMapper;
    private final Clock clock;
    private final Path uploadDir;
    private final long maxBytes;

    public UploadService(UploadMapper uploadMapper, Clock clock,
                         @Value("${app.upload-dir}") String uploadDir,
                         @Value("${app.upload-max-bytes}") long maxBytes) {
        this.uploadMapper = uploadMapper;
        this.clock = clock;
        this.uploadDir = Path.of(uploadDir).toAbsolutePath().normalize();
        this.maxBytes = maxBytes;
    }

    public UploadDto store(long userId, MultipartFile file) {
        if (file.isEmpty()) {
            throw new BadRequestException("文件为空");
        }
        if (file.getSize() > maxBytes) {
            throw new BadRequestException("文件过大（最大 10MB）");
        }
        final byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new BadRequestException("无法读取文件");
        }
        return storeBytes(userId, bytes);
    }

    /** Stores raw image bytes (also used by AI generation). */
    public UploadDto storeBytes(long userId, byte[] bytes) {
        if (bytes.length > maxBytes) {
            throw new BadRequestException("图片过大（最大 10MB）");
        }
        ImageType type = sniff(bytes);
        var image = readImage(bytes);
        if (type == null || image == null) {
            throw new BadRequestException("仅支持 JPG / PNG / WebP 图片");
        }

        String storageKey = UUID.randomUUID() + type.extension;
        try {
            Files.createDirectories(uploadDir);
            Files.write(uploadDir.resolve(storageKey), bytes);
        } catch (IOException e) {
            throw new IllegalStateException("文件保存失败", e);
        }

        Upload upload = new Upload();
        upload.setUserId(userId);
        upload.setStorageKey(storageKey);
        upload.setMime(type.mime);
        upload.setByteSize(bytes.length);
        upload.setWidth(image.width);
        upload.setHeight(image.height);
        upload.setCreatedAt(LocalDateTime.now(clock));
        uploadMapper.insert(upload);
        return new UploadDto(upload.getId(), upload.getMime(), upload.getByteSize(),
                upload.getWidth(), upload.getHeight());
    }

    @Transactional(readOnly = true)
    public ResourceWithType load(long id, long userId) {
        Upload upload = uploadMapper.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new NotFoundException("图片不存在"));
        Path file = uploadDir.resolve(upload.getStorageKey()).normalize();
        if (!file.startsWith(uploadDir) || !Files.exists(file)) {
            throw new NotFoundException("图片不存在");
        }
        return new ResourceWithType(new FileSystemResource(file), upload.getMime());
    }

    public record ResourceWithType(Resource resource, String mime) {
    }

    /** Sniffs magic bytes instead of trusting the client-provided content type. */
    private static ImageType sniff(byte[] bytes) {
        if (bytes.length >= 3 && (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8 && (bytes[2] & 0xFF) == 0xFF) {
            return ImageType.JPEG;
        }
        if (bytes.length >= 8 && (bytes[0] & 0xFF) == 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G'
                && bytes[4] == 0x0D && bytes[5] == 0x0A && bytes[6] == 0x1A && bytes[7] == 0x0A) {
            return ImageType.PNG;
        }
        if (bytes.length >= 12 && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') {
            return ImageType.WEBP;
        }
        return null;
    }

    private static Image readImage(byte[] bytes) {
        try {
            var image = ImageIO.read(new ByteArrayInputStream(bytes));
            return image == null ? null : new Image(image.getWidth(), image.getHeight());
        } catch (IOException e) {
            return null;
        }
    }

    private enum ImageType {
        JPEG("image/jpeg", ".jpg"),
        PNG("image/png", ".png"),
        WEBP("image/webp", ".webp");

        final String mime;
        final String extension;

        ImageType(String mime, String extension) {
            this.mime = mime;
            this.extension = extension;
        }
    }

    private record Image(int width, int height) {
    }
}
