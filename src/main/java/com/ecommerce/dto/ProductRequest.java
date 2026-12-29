package com.ecommerce.dto;

import com.ecommerce.validators.NoNullCharacters;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ProductRequest(
        @NotNull @Positive Long categoryId,
        @NotBlank @Size(min = 3, max = 255) @NoNullCharacters String productName,
        @NotBlank @Size(min = 6, max = 2000) @NoNullCharacters String description,
        @NotNull @PositiveOrZero Integer quantity,
        @NotNull @PositiveOrZero @Digits(integer = 10, fraction = 2) BigDecimal price,
        @NotNull @PositiveOrZero @DecimalMax("100") @Digits(integer = 10, fraction = 2) BigDecimal discount) {

    public ProductRequest {
        productName = productName == null ? null : productName.strip();
        description = description == null ? null : description.strip();
    }
}
