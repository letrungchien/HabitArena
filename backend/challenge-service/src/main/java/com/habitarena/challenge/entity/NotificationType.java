package com.habitarena.challenge.entity;

/** Loại thông báo, quyết định ref_id trỏ tới đâu: thói quen, check-in hoặc thử thách. */
public enum NotificationType {
    STREAK_AT_RISK, CHALLENGE_CHECKIN, LEADERBOARD_RANK_UP, SYSTEM
}
