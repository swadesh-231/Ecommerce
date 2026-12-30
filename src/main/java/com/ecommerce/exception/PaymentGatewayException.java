package com.ecommerce.exception;

public class PaymentGatewayException extends RuntimeException {
    String operation;

    public PaymentGatewayException() {
    }

    public PaymentGatewayException(String operation, Throwable cause) {
        super("Payment gateway could not %s".formatted(operation), cause);
        this.operation = operation;
    }
}
