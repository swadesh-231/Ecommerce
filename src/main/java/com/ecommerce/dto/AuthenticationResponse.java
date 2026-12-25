package com.ecommerce.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import org.springframework.http.ResponseCookie;

public record AuthenticationResponse(UserResponse user, @JsonIgnore ResponseCookie jwtCookie) {
}
