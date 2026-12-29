package com.habitarena.challenge.dto.response;

/**
 * Một dòng của bảng xếp hạng (openapi.yaml: LeaderboardEntry).
 *
 * @param rank          bằng điểm thì cùng hạng, ví dụ 1, 1, 3
 * @param currentStreak streak trong event check-in gần nhất, null khi chưa có
 */
public record LeaderboardEntry(long rank, Long userId, String displayName, String avatarUrl, long totalXp,
                               Integer currentStreak) {
}
