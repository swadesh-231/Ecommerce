package com.ecommerce.exception.file;

public class ImageUploadException extends RuntimeException {
    String fileName;
    String reason;

    public ImageUploadException() {
    }

    public ImageUploadException(String fileName, String reason) {
        super("Failed to upload image %s: %s".formatted(fileName, reason));
        this.fileName = fileName;
        this.reason = reason;
    }
}
