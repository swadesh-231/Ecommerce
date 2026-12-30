package com.ecommerce.exception;

public class InvalidFileException extends RuntimeException {
    String fileName;
    String reason;

    public InvalidFileException() {
    }

    public InvalidFileException(String fileName, String reason) {
        super("Invalid file %s: %s".formatted(fileName, reason));
        this.fileName = fileName;
        this.reason = reason;
    }
}
