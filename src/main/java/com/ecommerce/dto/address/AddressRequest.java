package com.ecommerce.dto.address;

import com.ecommerce.dto.validation.NoNullCharacters;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AddressRequest(
        @NotBlank @Size(min = 5, max = 255) @NoNullCharacters String street,
        @NotBlank @Size(min = 5, max = 255) @NoNullCharacters String buildingName,
        @NotBlank @Size(min = 4, max = 255) @NoNullCharacters String city,
        @NotBlank @Size(min = 2, max = 255) @NoNullCharacters String state,
        @NotBlank @Size(min = 2, max = 255) @NoNullCharacters String country,
        @NotBlank @Size(min = 5, max = 10) @NoNullCharacters String pincode) {
}
