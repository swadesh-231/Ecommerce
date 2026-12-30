package com.ecommerce.exception;

public class ResourceInUseException extends RuntimeException {
    String resourceName;
    String field;
    Long fieldId;
    String usedBy;

    public ResourceInUseException() {
    }

    public ResourceInUseException(String resourceName, String field, Long fieldId, String usedBy) {
        super("%s with %s: %d is used by %s and cannot be deleted".formatted(resourceName, field, fieldId, usedBy));
        this.resourceName = resourceName;
        this.field = field;
        this.fieldId = fieldId;
        this.usedBy = usedBy;
    }
}
