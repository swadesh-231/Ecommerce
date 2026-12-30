package com.ecommerce.exception;

public class OrderNotPayableException extends RuntimeException {
    Long orderId;
    String currentStatus;

    public OrderNotPayableException() {
    }

    public OrderNotPayableException(Long orderId, String currentStatus) {
        super("Order %d is not awaiting payment, its status is %s".formatted(orderId, currentStatus));
        this.orderId = orderId;
        this.currentStatus = currentStatus;
    }
}
