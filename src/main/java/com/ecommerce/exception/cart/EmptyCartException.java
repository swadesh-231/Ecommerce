package com.ecommerce.exception.cart;

public class EmptyCartException extends RuntimeException {
    Long cartId;

    public EmptyCartException() {
    }

    public EmptyCartException(Long cartId) {
        super("Cart is empty with cartId: %d".formatted(cartId));
        this.cartId = cartId;
    }
}
