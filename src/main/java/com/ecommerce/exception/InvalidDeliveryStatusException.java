package com.ecommerce.exception;

public class InvalidDeliveryStatusException extends RuntimeException {

    public InvalidDeliveryStatusException(Long deliveryId, String currentStatus, String requestedStatus) {
        super("Delivery %d cannot move from status %s to %s".formatted(deliveryId, currentStatus, requestedStatus));
    }
}
