package com.ecommerce.dto;

import com.ecommerce.entity.enums.DeliveryStatus;

import java.time.Instant;

public record DeliveryResponse(Long deliveryId, Long orderId, DeliveryStatus status, Instant createdAt,
                               Instant acceptedAt, Instant deliveredAt) {
}
