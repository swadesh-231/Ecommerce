package com.ecommerce.dto.order;

import com.ecommerce.dto.validation.NoNullCharacters;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record OrderStatusUpdateRequest(@NotBlank @Size(max = 255) @NoNullCharacters String status) {
}
