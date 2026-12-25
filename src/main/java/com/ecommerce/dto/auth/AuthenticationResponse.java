package com.ecommerce.dto.auth;

import com.ecommerce.dto.user.UserResponse;
import com.fasterxml.jackson.annotation.JsonIgnore;
import org.springframework.http.ResponseCookie;

public record AuthenticationResponse(UserResponse user, @JsonIgnore ResponseCookie jwtCookie) {
}
