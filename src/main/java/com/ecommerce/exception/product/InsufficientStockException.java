package com.ecommerce.exception.product;

public class InsufficientStockException extends RuntimeException {
    String productName;
    Integer requestedQuantity;
    Integer availableQuantity;

    public InsufficientStockException() {
    }

    public InsufficientStockException(String productName, Integer requestedQuantity, Integer availableQuantity) {
        super("Insufficient stock for %s: requested %d, available %d"
                .formatted(productName, requestedQuantity, availableQuantity));
        this.productName = productName;
        this.requestedQuantity = requestedQuantity;
        this.availableQuantity = availableQuantity;
    }
}
