package com.habitarena.auth.dto.request;

import jakarta.validation.constraints.NotBlank;

/** Body POST /api/v1/auth/login (openapi: LoginRequest). */
public record LoginRequest(
        @NotBlank(message = "Vui lòng nhập email.") String email,
        @NotBlank(message = "Vui lòng nhập mật khẩu.") String password
) {
}
