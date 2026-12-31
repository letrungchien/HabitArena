package com.habitarena.challenge.dto.realtime;

import java.time.Instant;

/** Khung chung của mọi message đẩy qua WebSocket (API contract phần II mục 1.3). */
public record RealtimeMessage<T>(String type, int version, Instant occurredAtUtc, T data) {

    public static final String LEADERBOARD_UPDATED = "LEADERBOARD_UPDATED";
    public static final String MEMBER_CHECKED_IN = "MEMBER_CHECKED_IN";
    public static final String NOTIFICATION_CREATED = "NOTIFICATION_CREATED";

    public static <T> RealtimeMessage<T> of(String type, Instant now, T data) {
        return new RealtimeMessage<>(type, 1, now, data);
    }
}
