package com.ecommerce.service;

import com.ecommerce.dto.UserResponse;
import com.ecommerce.entity.User;

public interface UserService {
    UserResponse getProfile(User user);
}
