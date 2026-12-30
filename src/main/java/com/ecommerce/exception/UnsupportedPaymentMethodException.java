package com.ecommerce.exception;

public class UnsupportedPaymentMethodException extends RuntimeException {
    String paymentMethod;
    String supportedMethod;

    public UnsupportedPaymentMethodException() {
    }

    public UnsupportedPaymentMethodException(String paymentMethod, String supportedMethod) {
        super("Payment method %s is not supported, use %s".formatted(paymentMethod, supportedMethod));
        this.paymentMethod = paymentMethod;
        this.supportedMethod = supportedMethod;
    }
}
