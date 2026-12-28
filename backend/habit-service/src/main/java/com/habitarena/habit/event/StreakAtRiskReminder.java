package com.habitarena.habit.event;

import java.time.LocalDate;

/** Payload v1 của topic habit.streak.at_risk.v1. */
public record StreakAtRiskReminder(Long userId, Long habitId, String habitTitle, LocalDate localDate,
                                   String timezoneIana, int currentStreak, int hoursRemaining) {

    /** Khoá xác định: chạy job lặp lại trong ngày vẫn ra cùng một eventId nên không nhắc trùng (ADR-0006). */
    public static String eventId(Long userId, Long habitId, LocalDate localDate) {
        return "rem-" + userId + "-" + habitId + "-" + localDate;
    }
}
