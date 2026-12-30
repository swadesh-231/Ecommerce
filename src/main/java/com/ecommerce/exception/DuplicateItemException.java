package com.ecommerce.exception;

public class DuplicateItemException extends RuntimeException {
    String resourceName;
    String field;
    Long fieldId;

    public DuplicateItemException() {
    }

    public DuplicateItemException(String resourceName, String field, Long fieldId) {
        super("%s is listed more than once with %s: %d".formatted(resourceName, field, fieldId));
        this.resourceName = resourceName;
        this.field = field;
        this.fieldId = fieldId;
    }
}
