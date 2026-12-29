package com.ecommerce.entity.enums;

public enum OrderStatus {
    ACCEPTED,
    PROCESSING,
    SHIPPED,
    DELIVERED,
    CANCELLED;

    public boolean canMoveTo(OrderStatus next) {
        if (this == DELIVERED || this == CANCELLED) {
            return false;
        }
        return next == CANCELLED || next.ordinal() > ordinal();
    }
}
