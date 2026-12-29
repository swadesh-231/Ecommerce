package com.ecommerce.dto;

import com.ecommerce.validators.NoNullCharacters;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CategoryRequest(@NotBlank @Size(min = 5, max = 255) @NoNullCharacters String categoryName) {

    public CategoryRequest {
        categoryName = categoryName == null ? null : categoryName.strip();
    }
}
