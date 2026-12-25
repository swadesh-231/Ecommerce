package com.ecommerce.dto.order;

import com.ecommerce.dto.validation.NoNullCharacters;
import com.ecommerce.entity.enums.PaymentMode;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record OrderRequest(
        @NotNull @Positive Long addressId,
        @NotNull PaymentMode paymentMethod,
        @Size(max = 255) @NoNullCharacters String pgName,
        @Size(max = 255) @NoNullCharacters String pgPaymentId,
        @Size(max = 255) @NoNullCharacters String pgStatus,
        @Size(max = 255) @NoNullCharacters String pgResponseMessage) {
}
