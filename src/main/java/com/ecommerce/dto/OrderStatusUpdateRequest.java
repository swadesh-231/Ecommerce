package com.ecommerce.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record OrderStatusUpdateRequest(@NotBlank @Size(max = 255) @NoNullCharacters String status) {
}
