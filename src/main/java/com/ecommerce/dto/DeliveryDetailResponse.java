package com.ecommerce.dto;

import com.ecommerce.entity.enums.DeliveryStatus;

public record DeliveryDetailResponse(Long deliveryId, Long orderId, DeliveryStatus status, String customerName,
                                     AddressResponse address, String navigationUrl) {
}
