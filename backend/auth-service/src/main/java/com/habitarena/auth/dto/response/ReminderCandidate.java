package com.habitarena.auth.dto.response;

/** Người dùng cần quét nhắc giữ chuỗi, trả cho habit-service qua API nội bộ. */
public record ReminderCandidate(Long userId, String timezoneIana) {
}
