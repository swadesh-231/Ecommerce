package com.ecommerce.entity.enums;

public enum DeliveryStatus {
    AVAILABLE,
    ACCEPTED,
    PICKED_UP,
    OUT_FOR_DELIVERY,
    DELIVERED,
    CANCELLED;

    public boolean isActive() {
        return this == ACCEPTED || this == PICKED_UP || this == OUT_FOR_DELIVERY;
    }

    public boolean canMoveTo(DeliveryStatus next) {
        return isActive() && next.ordinal() == ordinal() + 1;
    }
}
