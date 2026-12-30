package com.ecommerce.dto;

import com.ecommerce.entity.enums.DeliveryStatus;
import jakarta.validation.constraints.NotNull;

public record DeliveryStatusUpdateRequest(@NotNull DeliveryStatus status) {
}
