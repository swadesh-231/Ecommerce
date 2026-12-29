package com.ecommerce.dto;

import com.ecommerce.entity.enums.PaymentMode;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record OrderRequest(
        @NotNull @Positive Long addressId,
        @NotNull PaymentMode paymentMethod) {
}
