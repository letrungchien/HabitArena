package com.habitarena.auth.dto.response;

/** Thông tin rút gọn của người dùng trả kèm token (openapi: UserSummary). */
public record UserSummary(Long id, String email, String role, String displayName) {
}
