package com.ecommerce.dto;

import com.ecommerce.validators.NoNullCharacters;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AddressRequest(
        @NotBlank @Size(min = 5, max = 255) @NoNullCharacters String street,
        @NotBlank @Size(min = 5, max = 255) @NoNullCharacters String buildingName,
        @NotBlank @Size(min = 4, max = 255) @NoNullCharacters String city,
        @NotBlank @Size(min = 2, max = 255) @NoNullCharacters String state,
        @NotBlank @Size(min = 2, max = 255) @NoNullCharacters String country,
        @NotBlank @Size(min = 5, max = 10) @NoNullCharacters String pincode,
        @DecimalMin("-90") @DecimalMax("90") Double latitude,
        @DecimalMin("-180") @DecimalMax("180") Double longitude) {

    @AssertTrue(message = "latitude and longitude must be provided together")
    public boolean isCoordinatesComplete() {
        return (latitude == null) == (longitude == null);
    }
}
