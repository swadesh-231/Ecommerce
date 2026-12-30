package com.ecommerce.exception;

public class DeliveryNotAvailableException extends RuntimeException {

    public DeliveryNotAvailableException(Long deliveryId) {
        super("Delivery %d is no longer available".formatted(deliveryId));
    }
}
