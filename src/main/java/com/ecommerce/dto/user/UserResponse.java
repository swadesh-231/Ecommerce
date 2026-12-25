package com.ecommerce.dto.user;

import com.ecommerce.dto.address.AddressResponse;
import com.ecommerce.dto.cart.CartResponse;
import com.ecommerce.entity.enums.Role;

import java.util.List;
import java.util.Set;

public record UserResponse(Long userId, String userName, String email, Set<Role> roles,
                           List<AddressResponse> addresses, CartResponse cart) {
}
