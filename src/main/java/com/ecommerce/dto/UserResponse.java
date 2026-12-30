package com.ecommerce.dto;

import com.ecommerce.entity.enums.Role;

import java.util.Set;

public record UserResponse(
        Long userId,
        String userName,
        String email,
        Set<Role> roles
) {
}
