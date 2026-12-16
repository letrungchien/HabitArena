package com.habitarena.challenge.security;

/**
 * Người dùng đã xác thực, lấy từ JWT. userId luôn lấy từ token, không tin dữ liệu client gửi.
 *
 * @param role MEMBER | CHALLENGE_HOST | SYSTEM_ADMIN
 */
public record AuthenticatedUser(Long userId, String email, String role) {
}
