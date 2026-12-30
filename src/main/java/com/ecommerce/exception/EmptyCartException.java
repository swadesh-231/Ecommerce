package com.ecommerce.exception;

public class EmptyCartException extends RuntimeException {
    String field;
    Long fieldId;

    public EmptyCartException() {
    }

    public EmptyCartException(String field, Long fieldId) {
        super("Cart is empty with %s: %d".formatted(field, fieldId));
        this.field = field;
        this.fieldId = fieldId;
    }
}
