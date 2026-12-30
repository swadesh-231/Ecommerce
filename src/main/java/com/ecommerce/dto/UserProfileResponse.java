package com.ecommerce.dto;

import java.util.List;

public record UserProfileResponse(
        String userName,
        String email,
        List<AddressResponse> addresses,
        CartResponse cart
) {
}
