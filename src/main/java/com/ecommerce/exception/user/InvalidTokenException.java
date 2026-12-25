package com.ecommerce.exception.user;

public class InvalidTokenException extends RuntimeException {
    String tokenType;
    String reason;

    public InvalidTokenException() {
    }

    public InvalidTokenException(String tokenType, String reason) {
        super("Invalid %s token: %s".formatted(tokenType, reason));
        this.tokenType = tokenType;
        this.reason = reason;
    }
}
