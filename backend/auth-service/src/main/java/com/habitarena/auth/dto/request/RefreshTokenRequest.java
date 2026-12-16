package com.habitarena.auth.dto.request;

import jakarta.validation.constraints.NotBlank;

/** Body POST /api/v1/auth/refresh và /auth/logout (openapi: RefreshTokenRequest). */
public record RefreshTokenRequest(@NotBlank(message = "Thiếu refresh token.") String refreshToken) {
}
