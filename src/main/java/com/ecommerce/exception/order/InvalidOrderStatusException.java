package com.ecommerce.exception.order;

public class InvalidOrderStatusException extends RuntimeException {
    Long orderId;
    String currentStatus;
    String requestedStatus;

    public InvalidOrderStatusException() {
    }

    public InvalidOrderStatusException(Long orderId, String currentStatus, String requestedStatus) {
        super("Order %d cannot move from status %s to %s".formatted(orderId, currentStatus, requestedStatus));
        this.orderId = orderId;
        this.currentStatus = currentStatus;
        this.requestedStatus = requestedStatus;
    }
}
