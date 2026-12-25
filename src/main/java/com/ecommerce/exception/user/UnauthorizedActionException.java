package com.ecommerce.exception.user;

public class UnauthorizedActionException extends RuntimeException {
    String action;
    String resourceName;
    Long resourceId;

    public UnauthorizedActionException() {
    }

    public UnauthorizedActionException(String action, String resourceName, Long resourceId) {
        super("You are not allowed to %s %s with id: %d".formatted(action, resourceName, resourceId));
        this.action = action;
        this.resourceName = resourceName;
        this.resourceId = resourceId;
    }
}
