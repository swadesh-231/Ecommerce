package com.ecommerce.exception.payment;

public class PaymentFailedException extends RuntimeException {
    Long orderId;
    String reason;

    public PaymentFailedException() {
    }

    public PaymentFailedException(Long orderId, String reason) {
        super("Payment failed for orderId %d: %s".formatted(orderId, reason));
        this.orderId = orderId;
        this.reason = reason;
    }
}
