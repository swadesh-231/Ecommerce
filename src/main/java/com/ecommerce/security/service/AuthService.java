package com.ecommerce.security.service;

import com.ecommerce.dto.AuthTokens;
import com.ecommerce.dto.LoginRequest;
import com.ecommerce.dto.UserRequest;
import com.ecommerce.dto.UserResponse;

public interface AuthService {
    UserResponse registerUser(UserRequest request);

    AuthTokens login(LoginRequest request);

    AuthTokens refreshToken(String refreshToken);
}
