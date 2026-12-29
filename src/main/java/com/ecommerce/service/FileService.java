package com.ecommerce.service;

import com.ecommerce.dto.ImageUploadResponse;
import org.springframework.web.multipart.MultipartFile;

public interface FileService {
    ImageUploadResponse uploadImage(MultipartFile file, String folder);
    void deleteImage(String fileId);
}
