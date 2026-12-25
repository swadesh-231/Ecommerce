package com.ecommerce.exception;

public class ResourceAlreadyExistsException extends RuntimeException {
    String resourceName;
    String field;
    String fieldName;
    Long fieldId;

    public ResourceAlreadyExistsException() {
    }

    public ResourceAlreadyExistsException(String resourceName, String field, String fieldName) {
        super("%s already exists with %s: %s".formatted(resourceName, field, fieldName));
        this.resourceName = resourceName;
        this.field = field;
        this.fieldName = fieldName;
    }

    public ResourceAlreadyExistsException(String resourceName, String field, Long fieldId) {
        super("%s already exists with %s: %d".formatted(resourceName, field, fieldId));
        this.resourceName = resourceName;
        this.field = field;
        this.fieldId = fieldId;
    }
}
