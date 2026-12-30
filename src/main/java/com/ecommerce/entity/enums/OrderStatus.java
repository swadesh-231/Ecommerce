package com.ecommerce.entity.enums;

public enum OrderStatus {
    PENDING,
    ACCEPTED,
    PROCESSING,
    SHIPPED,
    DELIVERED,
    CANCELLED;

    public boolean canMoveTo(OrderStatus next) {
        if (this == DELIVERED || this == CANCELLED) {
            return false;
        }
        if (this == PENDING) {
            return next == CANCELLED;
        }
        return next == CANCELLED || next.ordinal() > ordinal();
    }
}
