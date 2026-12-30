package com.ecommerce.service.impl;

import com.ecommerce.dto.ImageUploadResponse;
import com.ecommerce.exception.ImageUploadException;
import com.ecommerce.exception.InvalidFileException;
import com.ecommerce.service.FileService;
import io.imagekit.client.ImageKitClient;
import io.imagekit.core.MultipartField;
import io.imagekit.errors.ImageKitException;
import io.imagekit.models.files.FileUploadParams;
import io.imagekit.models.files.FileUploadResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class FileServiceImpl implements FileService {
    private static final Map<String, String> EXTENSIONS = Map.of(
            "image/jpeg", ".jpg",
            "image/png", ".png",
            "image/webp", ".webp");

    private final ImageKitClient imageKitClient;

    @Override
    public ImageUploadResponse uploadImage(MultipartFile file, String folder) {
        String contentType = file.getContentType();
        if (file.isEmpty() || contentType == null || !EXTENSIONS.containsKey(contentType)) {
            throw new InvalidFileException(file.getOriginalFilename(),
                    "only non-empty JPEG, PNG and WebP images are allowed");
        }
        String fileName = UUID.randomUUID() + EXTENSIONS.get(contentType);

        try (InputStream content = file.getInputStream()) {
            FileUploadResponse response = imageKitClient.files().upload(FileUploadParams.builder()
                    .file(MultipartField.<InputStream>builder()
                            .value(content)
                            .filename(fileName)
                            .contentType(contentType)
                            .build())
                    .fileName(fileName)
                    .folder(folder)
                    .build());
            return new ImageUploadResponse(
                    response.url().orElseThrow(() -> new ImageUploadException(fileName, "no url was returned")),
                    response.fileId().orElseThrow(() -> new ImageUploadException(fileName, "no file id was returned")));
        } catch (IOException | ImageKitException e) {
            log.error("Image upload failed for {}", fileName, e);
            throw new ImageUploadException(fileName, "the image service is unavailable or rejected the file");
        }
    }

    @Override
    public void deleteImage(String fileId) {
        try {
            imageKitClient.files().delete(fileId);
        } catch (ImageKitException e) {
            log.warn("Could not delete image {} from ImageKit", fileId, e);
        }
    }
}
