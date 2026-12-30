package com.ecommerce.service;

import com.ecommerce.dto.UserProfileResponse;
import com.ecommerce.entity.User;

public interface UserService {
    UserProfileResponse getProfile(User user);
}
