package com.ecommerce.dto.user;

import com.ecommerce.dto.validation.MaxUtf8Bytes;
import com.ecommerce.dto.validation.NoNullCharacters;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UserRequest(
        @NotBlank @Size(max = 20) @NoNullCharacters String userName,
        @NotBlank @Email @Size(max = 50) String email,
        @NotBlank @Size(min = 8) @MaxUtf8Bytes(72) String password) {
}
