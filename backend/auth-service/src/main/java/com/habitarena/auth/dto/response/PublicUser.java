package com.habitarena.auth.dto.response;

/** Thông tin công khai của người dùng, trả cho challenge-service qua API nội bộ /internal/users/summaries. */
public record PublicUser(Long userId, String displayName, String avatarUrl) {
}
