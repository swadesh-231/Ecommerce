package com.ecommerce.dto.category;

import com.ecommerce.dto.validation.NoNullCharacters;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CategoryRequest(@NotBlank @Size(min = 5, max = 255) @NoNullCharacters String categoryName) {
}
