package com.habitarena.auth.dto.response;

import java.time.Instant;

/** Người dùng trong màn hình quản trị (openapi: AdminUser = UserSummary + active, createdAt). */
public record AdminUser(Long id, String email, String role, String displayName, boolean active, Instant createdAt) {
}
