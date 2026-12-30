package com.ecommerce.dto;

import com.ecommerce.entity.enums.Role;

import java.util.List;
import java.util.Set;

public record UserProfileResponse(
        Long userId,
        String userName,
        String email,
        Set<Role> roles,
        List<AddressResponse> addresses,
        CartResponse cart
) {
}
